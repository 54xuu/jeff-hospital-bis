# BIS 底座技术审查与整改 · 底座篇（G6～G8）

- 日期：2026-12-05
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G6 提交见 git log）
- 状态：进行中（G6 Redis 可选已完成并通过实机验收；G7、G8 未开始）
- 未决事项：
  - 内存模式只适用于单实例部署；多实例必须使用 `redis` 模式，本计划不做多实例高可用

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇，记录底座能力类目标的发现、修复与验证。

## G6 Redis 可选

### 发现

- Redis 是硬依赖：会话（Spring Session Data Redis）、登录失败计数（`StringRedisTemplate`）、缓存全部直接依赖 Redis，`RequiredEnvironmentConfiguration` 把 `BIS_REDIS_PASSWORD` 列为必需项。小医院单机部署只想装 JDK 与达梦时无法运行。
- `HealthController`、`StartupSelfCheck` 直接注入 `RedisConnectionFactory`，没有 Redis 就无法启动。
- 系统里没有「会话属于谁」的登记，做不了在线用户列表与强制下线（G14 运维监控需要）。

### 修复

新增环境变量 `BIS_STORE_TYPE`，取值 `redis`（默认）或 `memory`：

```mermaid
flowchart TB
  ENV["BIS_STORE_TYPE<br/>redis（默认）/ memory"]
  ENV --> MAIN["BisServerApplication.main<br/>memory 时激活 store-memory 配置档"]
  MAIN --> CFG{"bis.store.type"}
  CFG -->|redis| R["KeyValueStore = RedisKeyValueStore<br/>会话 = Spring Session Data Redis<br/>校验 BIS_REDIS_PASSWORD"]
  CFG -->|memory| M["KeyValueStore = MemoryKeyValueStore（Caffeine）<br/>会话 = InMemorySessionRepository<br/>排除 Redis 自动配置，缓存改 caffeine"]
  R --> LOCK["LoginLockServiceImpl"]
  M --> LOCK
  R --> ONLINE["OnlineSessionRegistry"]
  M --> ONLINE
  R --> HEALTH["HealthController / StartupSelfCheck<br/>探测 Redis"]
  M --> HEALTH2["HealthController / StartupSelfCheck<br/>跳过 Redis，details 增加 store 字段"]
  M --> MS["MemorySessionConfig<br/>@EnableSpringHttpSession"]
  MS --> MF["SessionRepositoryFilter<br/>InMemorySessionRepository"]
  R --> RF["SessionRepositoryFilter<br/>RedisSessionRepository"]
  MS -. "缺少它则退回容器会话" .-> TS["Tomcat 自身会话<br/>（不会发生）"]

- `bis-framework` 新增 `store` 包：
  - `BisStoreProperties`：`bis.store.type`、`bis.store.max-entries`，取值归一化并校验；
  - `KeyValueStore`：键值存储抽象（字符串读写、自增、过期、哈希），语义与 Redis 命令一致；
  - `RedisKeyValueStore`、`MemoryKeyValueStore`（Caffeine，有界、惰性过期）；
  - `InMemorySessionRepository`：进程内会话仓库，按每个会话的最后访问时间滑动过期；
  - `OnlineSessionRegistry`：在线会话登记，登录写入、登出与失效时移除，读取时清理已失效的登记；
  - `StoreConfig`：按 `bis.store.type` 装配键值存储；
  - `MemorySessionConfig`：内存模式的会话装配，用 `@EnableSpringHttpSession` 引入 Spring Session 过滤器并提供进程内会话仓库。
- `LoginLockServiceImpl` 改为面向 `KeyValueStore`，Redis 与内存共用一套逻辑。
- `AuthServiceImpl` 登录成功后登记会话、登出时移除登记；`RefreshLoginUserFilter` 使会话失效时同步移除登记。
- `BisServerApplication.main` 读到环境变量 `BIS_STORE_TYPE=memory` 时激活 `store-memory` 配置档：排除 `DataRedisAutoConfiguration` 与 `SessionDataRedisAutoConfiguration`，`spring.cache.type` 改为 caffeine。
- `application-network.yaml` 拆成两段：通用运行参数，以及 Redis 专属的连接池、会话与缓存设置（激活条件 `network & !store-memory`）。
- `RequiredEnvironmentConfiguration` 新增 `checkStoreType`：redis 模式才要求 `BIS_REDIS_PASSWORD`；memory 模式必须激活 `store-memory` 配置档，否则报「请通过环境变量 BIS_STORE_TYPE=memory 开启」；其余取值报「只能是 redis 或 memory」。
- `StartupSelfCheck` 与 `HealthController` 改为 `ObjectProvider<RedisConnectionFactory>`，内存模式跳过 Redis；`/api/health/details` 增加 `store` 字段，内存模式不返回 `redis` 字段。
- 部署：`.env.example` 增加存储类型说明，`deploy/run-backend.sh` 的 `APP_VARS` 增加 `BIS_STORE_TYPE`、`BIS_STORE_MAX_ENTRIES`，`deploy/README.md` 增加「存储类型」小节与常见问题，根 `README.md` 与项目 `AGENTS.md` 不再把 Redis 写成必选。

### 设计取舍

- 计划写的是「会话（`MapSessionRepository`）、登录锁定、缓存、会话登记各提供 redis 与 memory 两套实现」。实际落地为：`KeyValueStore` 提供两套实现，登录锁定与在线会话登记面向接口只写一套；会话在 redis 模式下用 Spring Session Data Redis，memory 模式下用自写的 `InMemorySessionRepository`。
- **没有使用 `MapSessionRepository`**：它永不过期，会话既不安全又随登录次数无界占用内存。
- 「必须用环境变量开启」而不是只改配置项：排除 Redis 自动配置发生在配置阶段，只有配置档能在此之前生效；只改 `bis.store.type` 时后端直接拒绝启动并给出提示，避免出现「配了内存模式却仍在连 Redis」的半生效状态。

### 实机验收中发现并修正的真实缺陷

G6 的第一版实机验收没有通过，暴露出三个单元测试发现不了的问题：

1. **内存模式实际走的是 Tomcat 容器自己的会话，进程内会话仓库形同虚设**。表现：登录、e2e 全部通过，但空闲 70 秒的会话仍返回 200。用 `--debug` 的条件评估报告和 actuator 的 `env` 端点定位到原因：Boot 4.1 的 `SessionRepositoryFilterConfiguration` 要求容器里已经有 `SessionRepositoryFilter` 这个 Bean，而这个 Bean 在 Redis 模式下由 Spring Session Data Redis 的自动配置提供。内存模式排除了 Redis 自动配置，过滤器一起被排除，Boot 也就不再注册会话过滤器，请求退回容器会话（32 位十六进制 Cookie、`server.servlet.session.timeout`、仓库里永远没有会话）。修复：新增 `MemorySessionConfig`，用 `@EnableSpringHttpSession` 显式引入过滤器并提供仓库。**教训：这类问题功能测试发现不了，必须有断言 Bean 装配的单元测试。** 已补 `MemorySessionConfigTest`（7 个用例），其中一个专门复现修复前的状态。
2. **内存模式下 `spring.cache.type` 的实际取值是 redis**。`setAdditionalProfiles` 把 `store-memory` 放在 `network` 之前，多个配置档并存时后激活的覆盖先激活的，`application-network.yaml` 的 `spring.cache.type: redis` 盖过了 `store-memory` 段的 caffeine。当前项目没有启用 Spring 缓存抽象，所以没有立刻出错，但只要以后加 `@EnableCaching`，内存模式就会因为找不到 Redis 连接工厂而启动失败。修复：把 Redis 专属配置拆到 `network & !store-memory` 段。actuator `env` 端点实测：内存模式 `caffeine`，Redis 模式 `redis`。
3. **验收脚本自身的三个错误**（顺带记录，避免下次再犯）：一条断言的「通过/失败」写反；`HEXISTS` 查在线登记时用了 Cookie 原值，而 Spring Session 的 Cookie 值是 Base64 编码的会话 ID，要先解码；本机 shell 里的 `grep` 被包装成 `ugrep` 且默认跳过二进制文件，搜 class 文件必须用 `command grep`。

### 代码复核中发现并修正的问题

- **内存会话仓库初版读写返回同一个对象**。反编译 Spring Session 4.1.2 的 `MapSessionRepository` 后确认，Spring 的实现有两项关键语义：读写都返回或保存副本（并发请求各持一份，互不干扰）；`save` 时若会话 ID 被更换过（`getOriginalId()`），旧 ID 立即作废（防会话固定）。初版两项都缺失：同一会话的并发请求共享一个 `HashMap`，且带着旧会话再次登录后旧会话 ID 仍然有效。已对齐 Spring 的实现并补单元测试。
- **Caffeine 的容量淘汰是延后执行的**：写满后立即读 `estimatedSize()` 会超出上限（实测上限 2 返回 50）。`estimatedSize()` 改为先 `cleanUp()` 再计数。
- **内存键值存储缺少 Redis 的类型校验**：哈希键自增、字符串键写哈希字段时静默产生混合条目。改为与 Redis 的 `WRONGTYPE` 一致直接报错，原值不变。
- **并发自增的原子性**：补了 8 线程 × 250 次的并发用例，确认 `Caffeine.asMap().compute` 对同一键是原子的。

### 验证

- `cd backend && ./mvnw -q clean package` 通过：182 个测试，0 失败（框架 55、系统 66、医院 13、科室 14、患者 20、服务端 14）。新增用例覆盖存储类型校验、内存键值存储与 Redis 语义一致性、并发自增、会话滑动过期、读写副本、更换会话 ID 后旧 ID 作废、内存会话装配（过滤器存在、使用进程内仓库、Boot 注册到容器、超时取值）、在线会话登记、环境变量校验、健康检查两种模式。
- `.tmp/verify/g6-store.sh`（实机）：见下方「验收记录」。

### 验收记录

2026-12-06 用 `.tmp/verify/g6-store.sh` 完整重跑，40 项断言全部通过，0 失败：

| 部分 | 断言 | 结果 |
| --- | --- | --- |
| 准备 | 由 `deploy/.env` 派生的 env 文件不含任何 `BIS_REDIS_*` 变量 | PASS |
| 一、内存模式启动（8080） | 进程环境无 `BIS_REDIS_*`；启动日志标明内存存储模式 | 2 PASS |
| 二、登录与会话 | Cookie 名 `bis_SESSION`；Cookie 值是 Base64 编码的 UUID（走的是 Spring Session）；`/me` 200；`details` 中 `store=memory`、无 `redis` 字段、`database=UP`；再次登录后旧会话 ID 立即 401；连续 5 次失败后第 6 次登录被锁 | 11 PASS |
| 三、重启 | 内存模式重启后旧 Cookie 访问 `/me` → 401 | PASS |
| 四、e2e | `pnpm test:e2e` 2 个用例通过（55 秒）；全程后端到 Redis 端口的连接数为 0 | 2 PASS |
| 五、配置错误提示 | redis 模式缺 Redis 口令 → 提示 `BIS_REDIS_PASSWORD`；只改配置项 `bis.store.type=memory` → 提示用环境变量开启；取值 `mysql` → 提示「只能是 redis 或 memory」 | 4 PASS |
| 六、滑动过期（临时实例，超时 1 分钟，Redis 指向不可达端口） | 正常启动；条件评估报告中 Redis 自动配置被排除、`SessionRepositoryFilterConfiguration` 与 `MemorySessionConfig` 均匹配；缓存实现为 caffeine；`spring.session.timeout` 取自 `BIS_SESSION_TIMEOUT`；登录后 40 秒访问 200，对照会话 70 秒未活动 401，持续活动的会话 80 秒时 200，停止活动 70 秒后 401 | 10 PASS |
| 七、切回 redis 模式 | `store=redis`、`redis=UP`；登录会话写入 Redis 的 `bis:online`，登出后被移除；`g1-escalation`、`g2-hospital`、`g3-privilege`、`g4-refactor`、`g5-session` 回归全部通过 | 9 PASS |

脚本结束时 8080 已恢复为 redis 模式，临时端口（8092、8093）与前端开发服务（8848）均已释放。

验收脚本在 `.tmp/verify/`（不入库）：`g6-store.sh` 为主验收；`g6-probe.sh`（内存模式）与 `g6-probe-redis.sh`（Redis 模式）是排查用的探针，启动临时实例并通过 actuator `env` 端点读取配置的实际取值与来源，今后排查「配置到底生效没有」可以直接复用。


### 给后续任务的注意事项

- **新增需要保存的小状态（计数、登记、幂等标记）一律走 `KeyValueStore`**，禁止在业务代码里直接注入 `StringRedisTemplate` 或 `RedisTemplate`，否则内存模式下会启动失败。
- 纯本地缓存（与存储类型无关）直接用 Caffeine，例如 G7 授权快照缓存、G11 字典缓存；缓存键不需要应用前缀（进程内数据不与他人共享）。
- 在线用户与强制下线（G14）直接使用 `OnlineSessionRegistry.listActive()` / `expire()`，不要另起一套。
- **改存储或会话相关代码后，必须同时跑两种模式的实机验收**。内存模式的很多问题在功能上表现不出来（登录照样成功），要看 Cookie 形态、条件评估报告和 actuator `env` 端点的实际取值。
- Spring Boot 4 的自动配置类换了包名：`org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration`、`org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisAutoConfiguration`、`org.springframework.boot.session.autoconfigure.SessionAutoConfiguration`；排除配置时写旧包名不会报错，只是不生效。
- Boot 4 不会替自定义 `SessionRepository` 注册会话过滤器：自定义会话仓库必须配 `@EnableSpringHttpSession`（或等价的 `SpringHttpSessionConfiguration`）。
- 多个配置档并存时后激活的覆盖先激活的；`setAdditionalProfiles` 加的配置档排在最前。要让某个配置档的条件性设置不被覆盖，用 `spring.config.activate.on-profile` 的表达式（如 `network & !store-memory`），不要依赖书写顺序。
- Spring Session 的 Cookie 值是 **Base64 编码**的会话 ID；验收脚本里要查 Redis 或做断言，先 `base64 -d`。
- Boot 4 的测试工具：`UserConfigurations` 在 `org.springframework.boot.context.annotation` 包，不再嵌套在 `ApplicationContextRunner` 里。
- `SessionProperties.determineTimeout` 在 Boot 4.1.3 中接收 `Supplier<Duration>`，不是 `Duration`；`spring.session.timeout` 优先于 `server.servlet.session.timeout`。
- 写内存态替代实现时，先反编译或读 Spring 对应实现的字节码确认语义，不要凭印象；本次「读写副本」与「旧 ID 作废」两项就是靠这个发现的。
- `ExecutorService` 在 Java 17 下不是 `AutoCloseable`（Java 19 才是），测试里要用 `shutdownNow`；`release=17` 编译会直接报错。
- 本机 shell 的 `grep` 是包装成 `ugrep` 的函数，默认跳过二进制文件；搜 class 文件用 `command grep`。
