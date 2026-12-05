# BIS 底座技术审查与整改 · 底座篇（G7～G8）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G6 提交 `0853be5`，G7 见 git log）
- 状态：已完成（G7 授权快照缓存、G8 医院数据自动隔离与达梦集成测试）
- 未决事项：
  - 授权快照缓存是进程内缓存，多实例之间最迟 60 秒同步；本计划不做跨实例失效广播
  - 集成测试用 surefire 而非 failsafe 运行（failsafe 的类加载器看不到本模块的类，实测），`-Pdm-it verify` 会顺带跑全部单元测试

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。G6 见[底座篇（G6）](BIS底座技术审查与整改-底座篇-G6.md)。

## G7 授权快照缓存

### 发现

- `RefreshLoginUserFilter` 对每个已登录请求调用 `loadLoginUser` 重新加载授权。用 Mapper 的 DEBUG 日志实测，**每个请求 6 条 SQL**：用户、用户角色、角色、角色权限、用户医院、权限码目录（最后一条只有超级管理员才有）；用户列表页一次 11 条。都是单表小查询，但在每个请求上原样重复。
- 「权限变更即时生效」正是靠每请求重查实现的。如果简单地把整个登录用户缓存起来，停用账号也会被延迟，这是安全问题，不只是性能问题。

### 修复

```mermaid
sequenceDiagram
  participant R as 已登录请求
  participant S as SecuritySnapshotServiceImpl
  participant DB as 达梦
  participant C as AuthorizationSnapshotCache
  participant A as 管理员变更
  R->>S: loadLoginUser(userId)
  S->>DB: 读用户行（每次 1 条 SQL）
  S->>C: get(userId)
  alt 未命中或已失效
    C->>DB: 角色、角色权限、医院绑定（4 条 SQL）
  end
  C-->>S: 授权快照
  S-->>R: LoginUser = 实时的用户行 + 缓存的授权
  A->>DB: 改角色权限 / 用户医院绑定
  A->>C: 事务提交后 evictRole / evictUser
  Note over R,C: 用户的下一个请求重新加载，立即按新授权判断
```

- 新增 `AuthorizationSnapshotCache`（Caffeine，按用户缓存角色、权限码、授权医院，写入 60 秒后过期，上限 1 万条）。
- `SecuritySnapshotServiceImpl.loadLoginUser` 拆成两段：**用户行实时读取**（停用、删除、改名立即生效）；**授权部分走缓存**。
- 失效钩子：`SysUserServiceImpl` 的 `update`（角色与医院绑定都在这里改）、`delete`、`updateStatus` 调 `evictUser`；`SysRoleServiceImpl` 的 `update`（权限与启停）、`delete` 调 `evictRole`，失效持有该角色的全部用户。
- **事务提交后才失效**（`TransactionSynchronization.afterCommit`）：提交前就失效，并发请求可能把旧数据重新装回缓存；事务回滚不失效。

### 设计取舍（与计划的差异）

- 计划的验收写的是「同一用户 20 次请求只加载 1 次」。实际落地为：**授权部分只加载 1 次，用户行每个请求仍然读 1 次**，每个请求的 SQL 由 6 条降到 1 条。没有把用户行也缓存的原因有两条：
  1. 停用与删除账号是授权上最敏感的操作，不应依赖「每个写操作都记得调失效钩子」才即时生效；
  2. Redis 模式支持多实例，各实例的本地缓存互不可见，钩子做不到跨实例即时，而用户行实时读没有这个问题。
- 60 秒过期是兜底：绕过服务直接改库，或另一个实例上的变更，最迟 60 秒生效。单实例、走服务接口的变更都是下一个请求即生效。
- 权限码目录只通过迁移脚本变化，而迁移在后端启动时执行、缓存随进程重建，所以不需要运行期的目录失效。

### 验证

- `cd backend && ./mvnw -q clean package` 通过：204 个测试，0 失败（框架 55、系统 88、医院 13、科室 14、患者 20、服务端 14）。新增 22 个用例：
  - `AuthorizationSnapshotCacheTest`（10 个）：20 次读取只加载 1 次、不同用户分别加载、`evictUser` 只失效对应用户、`evictRole` 只失效持有该角色的用户、`evictAll`、过期后重新加载、容量上限、事务提交后才失效、回滚不失效、无事务时立即失效。
  - `SecuritySnapshotServiceImplTest`（+6）：20 个请求授权只加载 1 次且用户行读 20 次、缓存已预热时停用立即 401、改名不需要失效、`evictUser` 后下一个请求按新权限、`evictRole` 后角色与权限清空、超级管理员的权限目录展开也进缓存。
  - `SysUserServiceImplTest`（+4）与 `SysRoleServiceImplTest`（+2）：各写操作调用了对应失效；变更失败时不失效。
- **每请求 SQL 条数实测**（`.tmp/verify/g7-sqlcount.sh`，临时实例开 Mapper DEBUG 日志）：

  | 接口 | G7 之前 | G7 之后 |
  | --- | --- | --- |
  | `GET /api/system/auth/me` | 6 | 1 |
  | `GET /api/system/user/page` | 11 | 6 |
  | `GET /api/health/details` | 6 | 1 |

- `.tmp/verify/g7-cache.sh`（实机，22 项断言全部通过）：临时用户登录并预热缓存后，由管理员逐项变更，用户的**同一个会话、下一个请求**即生效——
  - 角色收回审计权限 → 审计页 403，`/me` 权限列表同步，未受影响的权限照常 200；
  - 角色授予医院查看 → 医院列表 200；
  - 解除医院 B 绑定 → 查询医院 B 的科室树 403，医院 A 正常；恢复绑定 → 200；
  - 角色停用 → 403 且 `/me` 角色为空；启用 → 200；
  - 账号停用 → `/me` 与业务接口均 401。
- 回归：`g1-escalation`、`g2-hospital`、`g3-privilege`、`g4-refactor`、`g5-session`、`g6-store` 全部通过（见下方「验收记录」）。

### 验收记录

2026-12-06 授权路径改动后复跑此前全部验收脚本，108 项断言全部通过，0 失败：

| 脚本 | 断言 | 结果 |
| --- | --- | --- |
| `g1-escalation.sh` 授权上限守卫 | 18 | PASS |
| `g2-hospital.sh` 医院管理边界 | 15 | PASS |
| `g3-privilege.sh` 审计表最小权限 | 15 | PASS |
| `g4-refactor.sh` 工程整理 | 15 | PASS |
| `g5-session.sh` 命名空间与会话过期 | 6 | PASS |
| `g6-store.sh` Redis 可选（含其内部对 G1～G5 的复跑） | 39 | PASS |

### 给后续任务的注意事项

- **新增会改变用户角色、医院绑定，或角色权限、角色启停的写操作，必须调用 `AuthorizationSnapshotCache.evictUser` / `evictRole`**，否则变更最迟 60 秒才生效。G8 的自动隔离、G13 员工与账号关联、G14 强制下线等都会碰到这条。
- 用户行上的字段（用户名、显示名、启停）不需要失效，每个请求本来就是实时读的。
- 纯单元测试里只要代码路径走到 `LambdaUpdateWrapper.set(...)`，就要先 `TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), 实体.class)`，否则报 `can not find lambda cache for this entity`。只走拒绝路径的测试不需要。
- 想知道「某个接口到底执行了几条 SQL」用 `.tmp/verify/g7-sqlcount.sh` 的做法，比看代码可靠。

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

## G8 医院数据自动隔离与达梦集成测试

### 发现

- 医院范围原本只靠业务代码里的显式校验（`assertHospitalAccess` 等）。新模块漏写一次校验就会跨院泄露数据，而这类遗漏在界面上看不出来。
- 同一个坑还有更隐蔽的形态：`SELECT COUNT(*) FROM PATIENT` 这类没有 WHERE 的语句，MyBatis-Plus 自带的数据权限拦截器**整条跳过**，统计口径会跨院。
- 项目没有集成测试：所有测试都是 Mock Mapper 的单元测试，SQL 正确性（分页、方言、权限）一直靠人工点页面。

### 修复

```mermaid
flowchart LR
  SQL["Mapper SQL"] --> MPI["MybatisPlusInterceptor"]
  MPI --> DP["HospitalDataPermissionInterceptor<br/>（先）"]
  MPI --> PG["PaginationInnerInterceptor<br/>（后）"]
  DP --> REG["HospitalScopeTableRegistry"]
  DP --> SP["HospitalScopeProvider"]
  REG -->|隔离表| ADD["追加 HOSPITAL_ID IN (授权医院)"]
  REG -->|全局表| PASS["原样放行"]
  REG -->|未登记| ERR["抛错：数据范围未登记"]
  SP -->|无登录态 / 超管| PASS
```

- `bis-framework` 新增：
  - `HospitalScopeTableRegistry`：登记隔离表（表名 → 范围列）与全局表；未登记的表直接报错；
  - `HospitalScopeContributor`：各模块在装配时登记自己的表，模块删除时登记一起消失；
  - `HospitalScopeProvider`：当前请求的医院范围，由系统模块按登录用户实现；
  - `HospitalDataPermissionInterceptor`：按表追加条件，SELECT 与 UPDATE / DELETE 都覆盖。
- 登记：系统模块的 8 张表为全局表；`HOSPITAL` 按 `ID`、`DEPT` 与 `PATIENT` 按 `HOSPITAL_ID` 隔离。
- 拦截器顺序：数据隔离在分页之前，避免分页先把 SQL 包成派生表导致内层表识别不到。
- 集成测试：`deploy/init-db.sh --test` 建独立测试模式 `BIS_IT`（每次清空后由迁移器重建，只动测试模式）；`bis-server` 增加 `HospitalDataScopeIT` 与 Maven profile `dm-it`。

### 实机验收中发现的真实缺陷（都是单元测试发现不了的）

1. **拦截器对普通 SELECT 根本没生效**。第一版按 MyBatis-Plus 文档重写 `buildTableExpression`，单测和逻辑都「看起来对」，但实机跑起来条件一个都没加上——此前的隔离效果全部来自服务层原有的显式过滤。用 Mapper DEBUG 日志逐条比对 SQL 才发现：MyBatis-Plus 3.5.18 配 JSqlParser 5 时，普通 SELECT 实际走 `setWhere` + `DataPermissionHandler` 这条路径，父类的 `buildTableExpression` 回调不会触发。
2. **没有 WHERE 的语句会被整条跳过**。即使走对路径，父类实现也是「有原 WHERE 才拼条件」，`SELECT COUNT(*) FROM PATIENT` 这类统计语句完全不受控，属于静默的跨院数据泄露风险。
3. **UPDATE / DELETE 的改写不落地**。父类 `beforePrepare` 在同样版本组合下解析了语句但最终 SQL 原样下发（`UPDATE DEPT SET name=? WHERE id=?` 没有医院条件），改外院数据可以成功。改为本类直接接管 `beforePrepare`，解析后重写 `BoundSql`。
4. **JSqlParser 5 的 `Parenthesis` 不能用构造参数**（`new Parenthesis(expr)` 编译不过，`setExpression` 在空表达式列表上抛 `IndexOutOfBoundsException`）。最终改为「拼 SQL 文本后整条重新解析」，避开父子节点的构造差异。

### 验证

- `cd backend && ./mvnw -q clean package`：单元测试 219 个，0 失败（框架 70、系统 88、医院 13、科室 14、患者 20、服务端 14）。
- `cd backend && set -a && . ../deploy/.env && set +a && ./mvnw -q -Pdm-it verify`：在真实达梦的 `BIS_IT` 模式上跑 8 个集成测试，全部通过：
  - 非超管只见授权医院（医院、科室、患者三类查询）；
  - 按 ID 读外院数据为空；
  - 改、删外院数据影响 0 行，外院数据未被改动；
  - 分页查询的总数也只统计授权医院；
  - 一个医院都没授权的用户查不到任何数据；
  - 超级管理员不受限；
  - 没有登录态（启动初始化、定时任务）不受限；
  - 未登记的表直接报错（`数据范围未登记`）。
- `.tmp/verify/g8-isolation.sh`（实机，15 项断言全部通过）：上述行为在真实后端上逐条复现；外院数据按 ID 读返回 404（自动隔离使查询为空），显式校验的接口返回 403，外院数据本身未受影响。
- 前端 `pnpm test:e2e` 2 个用例通过（后端已启用自动隔离）。
- 回归：`g1-escalation`、`g2-hospital`、`g3-privilege`、`g4-refactor` 全部通过。

### 给后续任务的注意事项

- **新增带医院范围的表（含 `HOSPITAL_ID`）必须在自己模块里登记为隔离表**：`registry.registerIsolated("表名", "HOSPITAL_ID")`；与医院无关的新表登记为全局表。漏登记不会静默放行，执行 SQL 时直接报错（G15 的 `WF_INSTANCE` / `WF_TASK`、G16 的检验报告表都要登记）。
- **不要用 `@InterceptorIgnore(dataPermission = "true")` 绕过隔离**，除非是后台修复任务并写了注释说明；这是唯一能绕过自动隔离的地方。
- 集成测试用 `init-db.sh --test` 清空 `BIS_IT`，只动测试模式；不要把它指向业务模式。
- `HospitalScopeProvider` 必须在框架里保持「无登录态 = 不过滤」的语义，否则定时任务与启动初始化会被挡住；相应地，任何需要跨院的后台任务都是在无登录态下运行的。
- 判断隔离是否真的生效，看 SQL 日志比对，不要看接口返回——服务层的显式过滤会掩盖拦截器失效。
