# BIS 底座技术审查与整改 · 工程篇（G4～G5）

- 日期：2026-12-05
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G4 提交 `27960c5`，G5 见 git log）
- 状态：已完成（G4 工程整理、G5 命名空间与会话过期）
- 未决事项：
  - 已删除的重复端点被请求时返回 500 而不是 405，由 G9 补齐全局异常处理后把 `.tmp/verify/g4-refactor.sh` 的断言收紧为 405
  - 本机浏览器的旧会话 Cookie 名由 `BIS_SESSION` 变为 `bis_SESSION`，升级后需重新登录一次

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇，记录两个工程类目标的发现、修复与验证。

## G4 工程整理

### 发现

一批影响「复制成新系统」的工程问题：

- 迁移脚本全部堆在 `bis-server`，业务模块删了脚本还在，新系统会带着用不到的表结构；
- 表前缀混用：底座表是 `SYS_`，三张业务表是 `BIS_`，其余底座表 `BIS_SCHEMA_VERSION` 也带 `BIS_`。`BIS_` 前缀只覆盖三张表，项目复制改名后失去意义；
- 用户与角色接口各有一对重复端点（ID 由请求体或查询参数传入），前端从未调用，只增加攻击面；
- `.env.example` 的 `BIS_REDIS_DB` 与后端读取的 `BIS_REDIS_DATABASE` 不一致，配置了不生效；
- 没有启动脚本，手工 `source deploy/.env` 会把 SYSDBA 口令一并带进后端进程环境；
- `/api/health` 匿名暴露数据库、Redis 状态与迁移版本；
- 迁移脚本校验和不一致时默认只告警，被误改的已执行脚本不会被发现。

### 修复

- 迁移脚本归位：`V2`～`V5` 用 `git mv` 移到各模块的 `src/main/resources/db/migration/dm/`，内容与校验和不变；跨模块的 `V1`、`V6`、`V7` 留在 `bis-server`。迁移器按 `classpath*:` 汇总全部模块的脚本。
- 新增 `V7` 把 `BIS_HOSPITAL`、`BIS_DEPT`、`BIS_PATIENT` 改名为 `HOSPITAL`、`DEPT`、`PATIENT`，主键约束与 12 个索引同步改名；三个 `@TableName` 同步更新。脚本可重入：每一步先按当前模式查旧名是否存在，任一步失败后重启即可从断点继续；不写死模式名。
- 删除 4 个重复端点；入参记录里的 `id` 字段保留（前端表单整体提交），注明以路径参数为准。
- `.env.example` 与文档改为 `BIS_REDIS_DATABASE`，本机 `.env` 同步改名。
- 新增 `deploy/lib/env.sh`（公共的环境变量解析）与 `deploy/run-backend.sh`（只导出应用所需变量后启动），`init-db.sh` 改用公共函数。
- 健康检查：匿名 `GET /api/health` 只返回 `status`；新增需登录的 `GET /api/health/details` 返回依赖状态与最新迁移版本。
- 迁移脚本校验和不一致时默认中止启动。

```mermaid
flowchart LR
  subgraph modules[各业务模块 jar]
    S["bis-module-system<br/>V2__system.sql"]
    H["bis-module-hospital<br/>V3__hospital.sql"]
    D["bis-module-dept<br/>V4__dept.sql"]
    P["bis-module-patient<br/>V5__patient.sql"]
  end
  subgraph server[bis-server]
    V1[V1__baseline.sql]
    V6[V6__fix_unique_delete.sql]
    V7[V7__rename_business_tables.sql]
  end
  S --> L["MigrationScriptLoader<br/>classpath*:db/migration/dm/V*__*.sql"]
  H --> L
  D --> L
  P --> L
  V1 --> L
  V6 --> L
  V7 --> L
  L --> M["按版本号升序执行<br/>SHA-256 校验和不一致即中止启动"]
```

### 顺带修复的真实缺陷

迁移脚本切分器 `SqlScriptSplitter` 在 PL/SQL 块用 `END;` 结束后，没有丢弃紧跟的 `/`，而是把它拼到了下一条语句的开头。`V1`～`V6` 都是普通语句所以从未暴露，`V7` 是第一个带 PL/SQL 块的脚本，照原样上线会直接迁移失败。新写的切分器单元测试在动数据库之前拦下了它，已修复并补了 6 条用例（除号不受影响）。

### 验证

- 单元测试：`./mvnw -q test` 通过，全量 128 条（本目标新增 11 条：切分器 6、`V7` 脚本结构 2、健康检查 3）。
- 表改名（本机库实测）：
  - `BIS_SCHEMA_VERSION` 已登记 `V7__rename_business_tables.sql`；
  - 三张表行数改名前后一致（医院 17、科室 6、患者 6）；
  - 旧表、旧索引残留 0 个；新索引 12 个、新主键 3 个；表注释 3 条、字段注释 49 条完好；应用账号在三张表上的授权完整。
- 接口回归：G1、G2、G3 的验收脚本在新表名下复跑全部通过；`.tmp/verify/g4-refactor.sh`（临时脚本，不入库）15 项断言通过：匿名健康检查只含 `status`、`details` 匿名 401、登录后可见 `schemaVersion=7`、4 个重复端点已不再被处理、改名后的医院 / 科室 / 患者接口读写正常。
- 部署脚本：`init-db.sh` 重构后复跑通过；用桩 `java` 确认 `run-backend.sh` 只导出应用变量，SYSDBA 与 SYSAUDITOR 口令没有进入进程环境。
- 前端：`pnpm lint`、`pnpm typecheck` 0 error，`pnpm test:e2e` 2 条冒烟用例通过。

### 遗留到后续目标

- 已删除的端点被请求时目前返回 500「系统内部错误」而不是 405：全局异常处理缺少「方法不支持」的映射，由 G9 补齐并把 `g4-refactor.sh` 的断言收紧为 405。

### 达梦实测约束（踩坑记录）

- `ALL_COL_COMMENTS.OWNER` 记的是用户名（`BIS_MIG`）而不是模式名（`BIS`），按模式名查会得到空结果；
- 表改名用 `ALTER TABLE ... RENAME TO`，索引用 `ALTER INDEX ... RENAME TO`，约束用 `ALTER TABLE ... RENAME CONSTRAINT ... TO ...`，三者均可用；改名后表注释、字段注释与对象授权都随表保留；
- 建议先在临时探测表上验证 DDL 语法再写迁移脚本：本次用一张自建的探测表验证了全部改名语法，探测表已删除。

### 给后续任务的注意事项

- 新增迁移脚本放在模块自己的 `db/migration/dm/`，跨模块的放 `bis-server`；已执行的脚本不得修改。
- 带条件的 DDL 用 PL/SQL 匿名块（`DECLARE ... BEGIN ... END;` 后单独一行 `/`），块内注释只用 ASCII；用 `SYS_CONTEXT('USERENV','CURRENT_SCHEMA')` 取当前模式，以便 G8 的测试模式重放。
- 后端新增环境变量时，同步 `deploy/run-backend.sh` 的 `APP_VARS` 列表。

## G5 命名空间与会话过期

### 发现

- 命名空间全部硬编码：会话 Cookie 名 `BIS_SESSION`、Redis 键前缀 `bis:session`、`bis:login:*`、`bis:cache:`，以及前端本地存储键 `bis-user-info`。本底座要复制成多个系统，一旦两个系统部署在同一浏览器域下，Cookie 名相同会互相覆盖——登录 A 系统就把 B 系统挤下线；共用一个 Redis 实例时键也会互相串。
- 会话滑动过期只有配置、从未实测，不确定持续操作的用户的会话会不会在固定时长后被强制下线。

### 修复

- 新增应用标识 `BIS_APP_KEY`（默认 `bis`，配置项 `bis.app.key`），`BisAppProperties` 启动时校验格式（小写字母开头，2～32 位，只含小写字母、数字、下划线、中划线），不合法直接拒绝启动。由它派生：
  - 会话 Cookie 名：`<key>_SESSION`；
  - Spring Session 的 Redis 命名空间：`<key>:session`；
  - 缓存键前缀：`<key>:cache:`；
  - 登录失败计数的键：`<key>:login:fail:<用户名>`、`<key>:login:lock:<用户名>`。
- 前端 `platform-config.json` 新增 `AppKey`，驱动本地用户快照键（`<AppKey>-user-info`）与模板本地存储命名空间（`<AppKey>-`）。原来的 `ResponsiveStorageNameSpace` 改为派生值，不再单独配置，避免两处不一致；`AppKey` 不合法时回退为 `bis` 并在控制台告警。
- 复制底座生成新系统时，只需把 `BIS_APP_KEY` 与 `AppKey` 改成同一个值，两端的命名空间一起切换。
- 冒烟测试新增命名空间断言：本地存储含 `<AppKey>-user-info`、不含旧前缀 `responsive-`，会话 Cookie 名为 `<AppKey>_SESSION` 且为 HttpOnly。
- `deploy/run-backend.sh` 的变量列表、`.env.example`、根 `README.md` 的配置点表与启动说明、`deploy/README.md` 同步更新。

```mermaid
sequenceDiagram
  participant B as 浏览器
  participant S as bis-server
  participant R as Redis
  B->>S: 登录
  S->>R: 写入会话，TTL 为超时时长
  Note over B,R: 40 秒后
  B->>S: GET /api/system/auth/me
  S->>R: 刷新最后访问时间并重置 TTL
  S-->>B: 200
  Note over B,R: 再过 40 秒（距登录已 80 秒，超过 60 秒超时）
  B->>S: GET /api/system/auth/me
  S->>R: 再次续期
  S-->>B: 200
  Note over B,R: 70 秒不访问
  B->>S: GET /api/system/auth/me
  S-->>B: 401 会话已失效
```

### 验证

- 单元测试：`./mvnw -q test` 通过，全量 133 条（本目标新增 5 条：应用标识校验与派生 4、登录锁定键跟随应用标识 1）。
- 会话滑动过期实测（`.tmp/verify/g5-session.sh`，临时脚本，不入库）：临时启动一个应用标识随机、会话超时 1 分钟、端口 8091 的实例，与主实例共用达梦和 Redis。
  - Cookie 名为 `<应用标识>_SESSION`，HttpOnly；
  - 登录后 40 秒访问 `/me` → 200；
  - 对照：另一个登录后一直不活动的会话，70 秒时访问 → 401，说明超时确实生效；
  - 持续活动的会话在 80 秒时访问 → 200，已超过 60 秒，说明按最后一次访问续期；
  - 最后一次访问 70 秒后再访问 → 401；
  - 主实例（默认应用标识）Cookie 名为 `bis_SESSION`；临时实例在脚本结束时停止。
- Redis 键前缀：`bis:login:fail:<用户名>`、`bis:session:sessions:<会话 ID>`（探测用的失败计数键已删除）。
- 前端：`pnpm lint`、`pnpm typecheck` 0 error，`pnpm test:e2e` 2 条冒烟用例通过（含新增的命名空间断言）。

### 结论与踩坑记录

- 会话滑动过期在默认配置下已经生效，不需要调整 `save-mode`：Spring Session 在每个请求读取会话时刷新最后访问时间，并在请求结束时重置 Redis 的过期时间。
- Spring Boot 4 要求被 `@EnableConfigurationProperties` 注册的类自带 `@ConfigurationProperties` 注解。首版漏写导致主实例启动失败，已修复并补了启动验证。

### 给后续任务的注意事项

- 新增 Redis 键一律以 `BisAppProperties.redisNamespace()` 为前缀，不得写死 `bis:`。
- 新增浏览器本地存储键一律以 `appKey()` 为前缀。
- 需要临时实例做验收时，给它一个随机的 `BIS_APP_KEY`，即可与主实例安全共用达梦与 Redis（`.tmp/verify/g5-session.sh` 可作模板）。
