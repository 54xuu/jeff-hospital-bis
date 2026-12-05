# BIS 底座技术审查与整改 · 运维监控篇（G14）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G14 见 git log）
- 状态：已完成（G14 运维监控）
- 未决事项：
  - 定时任务按单实例设计，多实例部署需要分布式锁（不在本次范围）
  - 审计导出上限 1 万条；更大的数据量应走异步导出任务
  - 内置的审计清理任务默认停用，需管理员确认保留天数后手工启用

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G14 运维监控

### 发现

- 没有任何运维视角：谁在线看不到、有问题想强退某个会话做不到，出问题只能重启。
- 定时任务没有承载：审计日志会无限增长，没有清理手段；应用账号对审计表也没有 DELETE 权限（G3 的最小权限），清理必须用迁移账号。
- 审计日志只能在页面上一页页看，没法交给审计科或导出核对。

### 修复

- `V14__ops.sql`：`SYS_JOB`（任务定义）、`SYS_JOB_LOG`（执行日志）与权限码 `system:online:list`、`system:job:list/save/run`、`system:audit:export`；种入内置任务 `audit-cleanup`（默认停用）。
- 在线用户：`GET /api/system/online/list` 返回有效会话（来自 `OnlineSessionRegistry`），`DELETE /api/system/online/{sessionId}` 强制下线（会话立即失效，对方下一次请求 401），并写审计。
- 定时任务：
  - `BisJobHandler` SPI，按编码从 Spring 容器取实现；
  - `JobService` 负责列表、启停、立即执行与日志；`JobScheduler` 每 30 秒扫描一次，用 Spring 的 `CronExpression` 判断是否到期；
  - 内置 `AuditCleanupJobHandler` 用**迁移账号连接**删除超过保留天数（`bis.job.audit-retain-days`，最小 30 天）的审计日志——应用账号没有 DELETE 权限，这是刻意设计；
  - 截止时间在 Java 里算好再作为参数传入，不依赖数据库日期函数。
- 审计导出：`GET /api/system/audit/export` 用 FastExcel（1.3.0，锁进 BOM）输出 xlsx，筛选条件与分页接口一致，上限 1 万条。
- 前端：运维监控菜单组（在线用户、定时任务、登录日志），审计页增加「导出 Excel」；登录日志复用审计接口并按 `action=auth:login` 过滤。

### 验证

- 后端 `./mvnw -q clean package`：271 个单元测试，0 失败（本目标以实机验收为主）。
- `.tmp/verify/g14-ops.sh`（实机，13 项断言全部通过）：
  - 在线列表能查到刚登录的用户；强制下线后该用户下一次请求 401，重复下线返回 404；
  - 内置审计清理任务在列表中且默认停用；立即执行返回 SUCCESS 并记录执行日志；
  - 审计导出返回 200，文件以 `PK` 开头且包含 `xl/worksheets/sheet1.xml`（真正的 xlsx）。
- 前端 `pnpm lint`、`pnpm typecheck`、`pnpm build` 0 error；`pnpm test:e2e` 2 个用例通过（覆盖新增的三个运维菜单）。

### 给后续任务的注意事项

- **需要 DELETE 历史数据或 DDL 的运维动作一律走 `MigrationJdbc`**（迁移账号），不要给应用账号补权限。
- 新增定时任务：实现 `BisJobHandler` 并在 `SYS_JOB` 里加一行（迁移脚本，幂等）；不要让任务无限增长日志，必要时在任务里自带清理。
- 定时任务里没有登录态，G8 的医院隔离不会生效——这正是后台任务需要的语义，但**任务里写业务数据时要自己控制范围**。
- 审计导出只导出当前筛选条件、最多 1 万条；前端提示里不要承诺「全部导出」。
