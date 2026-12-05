# BIS 底座技术审查与整改

- 日期：2026-12-05
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（26 个目标，逐个提交，提交尾注带计划路径）
- 状态：进行中（G1～G23、G25 已完成；G24 Windows 工具链与 G26 视觉/品牌定稿需用户确认后勾选）
- 未决事项：
  - G24 Windows 交付工具链已交付脚本，需用户在 Windows Server 上实测确认，确认前保持未完成
  - G26 Logo 定稿与界面截图需用户确认（6 个候选在 `.tmp/logo-candidates/index.html`，截图在 `web/.tmp/final-shots/`），确认前保持未完成
  - 麒麟等国产 Linux、ARM64、国产 JDK、国产浏览器本机无法实测，只出验证清单，不得表述为已支持

## 背景

BIS 是后续所有收费项目的公共底座，底座的问题会传导到每个交付。按原始开发需求做技术总监级审查后，发现 3 个安全漏洞、一批设计与功能缺陷，以及与「医院场景的 ruoyi-vue-pro」定位之间的能力缺口，形成 26 个整改目标。

目标之间的依赖关系：

```mermaid
flowchart LR
  G1[G1 授权上限守卫] --> G2[G2 医院管理边界] --> G3[G3 审计表最小权限] --> G4[G4 工程整理]
  G4 --> G5[G5 命名空间与会话过期] --> G6[G6 Redis 可选] --> G7[G7 授权快照缓存] --> G8[G8 自动隔离与达梦集成测试]
  G8 --> G9[G9 审计增强] --> G10[G10 密码策略与个人中心] --> G11[G11 数据字典] --> G12[G12 业务模块修正]
  G12 --> G13[G13 员工管理] --> G14[G14 运维监控] --> G15[G15 审核工作流引擎] --> G16[G16 检验报告示例]
  G16 --> G17[G17 品牌配置点与 Logo 候选] --> G18[G18 布局清理与菜单重组] --> G19[G19 列表表单体验与工作台] --> G20[G20 冒烟扩展]
  G20 --> G21[G21 兼容性验证] --> G22[G22 jar 内置前端] --> G23[G23 Linux 交付工具链] --> G24[G24 Windows 交付工具链]
  G21 --> G25[G25 文档与总结]
  G23 --> G25
  G19 --> G26[G26 视觉验收与品牌定稿]
  G25 --> G26
```

## 进度

详细记录按阶段分篇，单篇不超过 20 KB；每个目标记录「发现 → 修复 → 验证」与给后续任务的注意事项。

| 目标 | 内容 | 状态 | 详细记录 |
| --- | --- | --- | --- |
| G1 | 授权上限守卫 | 已完成 | [安全篇](BIS底座技术审查与整改-安全篇-G1-G3.md) |
| G2 | 医院管理边界 | 已完成 | [安全篇](BIS底座技术审查与整改-安全篇-G1-G3.md) |
| G3 | 审计表最小权限 | 已完成 | [安全篇](BIS底座技术审查与整改-安全篇-G1-G3.md) |
| G4 | 工程整理（迁移归位、表改名、删重复端点） | 已完成 | [工程篇](BIS底座技术审查与整改-工程篇-G4-G5.md) |
| G5 | 命名空间与会话过期 | 已完成 | [工程篇](BIS底座技术审查与整改-工程篇-G4-G5.md) |
| G6 | Redis 可选 | 已完成 | [底座篇](BIS底座技术审查与整改-底座篇-G6.md) |
| G7 | 授权快照缓存 | 已完成 | [底座篇](BIS底座技术审查与整改-底座篇-G7-G8.md) |
| G8 | 自动隔离与达梦集成测试 | 已完成 | [底座篇](BIS底座技术审查与整改-底座篇-G7-G8.md) |
| G9 | 审计增强与异常处理 | 已完成 | [审计与异常篇](BIS底座技术审查与整改-审计与异常篇-G9.md) |
| G10 | 登录加固、密码策略与个人中心 | 已完成 | [账号安全篇](BIS底座技术审查与整改-账号安全篇-G10.md) |
| G11 | 数据字典 | 已完成 | [基础数据篇](BIS底座技术审查与整改-基础数据篇-G11.md) |
| G12 | 业务模块修正 | 已完成 | [业务模块篇](BIS底座技术审查与整改-业务模块篇-G12.md) |
| G13 | 员工管理 | 已完成 | [员工篇](BIS底座技术审查与整改-员工篇-G13.md) |
| G14 | 运维监控 | 已完成 | [运维监控篇](BIS底座技术审查与整改-运维监控篇-G14.md) |
| G15 | 审核工作流引擎 | 已完成 | [工作流篇](BIS底座技术审查与整改-工作流篇-G15.md) |
| G16 | 检验报告示例模块 | 已完成 | [检验示例篇](BIS底座技术审查与整改-检验示例篇-G16.md) |
| G17 | 品牌配置点与 Logo 候选 | 已完成 | [品牌篇](BIS底座技术审查与整改-品牌篇-G17.md) |
| G18 | 布局清理与菜单重组 | 已完成 | [布局清理篇](BIS底座技术审查与整改-布局清理篇-G18.md) |
| G19 | 列表表单体验与工作台 | 已完成 | [列表与工作台篇](BIS底座技术审查与整改-列表与工作台篇-G19.md) |
| G20 | 冒烟扩展与生产构建 | 已完成 | [冒烟与构建篇](BIS底座技术审查与整改-冒烟与构建篇-G20.md) |
| G21 | 兼容性验证（JDK 17、Chromium 109） | 已完成 | [兼容性篇](BIS底座技术审查与整改-兼容性篇-G21.md) |
| G22 | jar 内置前端 | 已完成 | [内置前端篇](BIS底座技术审查与整改-内置前端篇-G22.md) |
| G23 | Linux 交付工具链 | 已完成 | [交付工具链篇](BIS底座技术审查与整改-交付工具链篇-G23.md) |
| G24 | Windows 交付工具链（需用户实测确认） | 脚本已交付，待用户确认 | — |
| G25 | 文档与总结 | 已完成 | [文档收尾篇](BIS底座技术审查与整改-文档收尾篇-G25.md) |
| G26 | 视觉验收与品牌定稿（需用户确认） | 待用户确认 | — |

## 后续任务必读的约定

从前二十三个目标沉淀下来、会影响后续所有开发的规则：

**数据库与迁移**

- 已执行的迁移脚本不得修改，校验和不一致时后端默认中止启动；新增迁移放模块自己的 `src/main/resources/db/migration/dm/`，跨模块的放 `bis-server`。
- 新权限码必须幂等写入 `SYS_PERMISSION`；新增带 `HOSPITAL_ID` 的表必须实现 `HospitalReferenceChecker`。
- 新增「只追加」或「只读」表时，同时修改 `DatabaseMigrator.TABLE_PRIVILEGES` 与 `deploy/sql/00_init_schema.sql`；需要修改或删除受限表的操作必须走迁移账号的独立连接。
- 带条件的 DDL 用 PL/SQL 匿名块（`DECLARE ... BEGIN ... END;` 后单独一行 `/`），块内注释只用 ASCII；用 `SYS_CONTEXT('USERENV','CURRENT_SCHEMA')` 取当前模式，不写死模式名。
- 表命名：底座 `SYS_`，流程 `WF_`，业务域表不加前缀。

**权限与数据范围**

- 用户、角色、权限码、医院的任何授权都不能超出操作者自身范围，新写操作接入 `GrantGuard`。
- 角色、权限码、授权医院走 60 秒本地缓存；新增会改变它们的写操作必须调用 `AuthorizationSnapshotCache.evictUser` / `evictRole`，否则变更最迟 60 秒才生效。账号启停不走缓存，不需要失效。
- 写入类操作统一调用 `requireActiveHospital`，读取用 `assertHospitalAccess`。
- 带 `HOSPITAL_ID` 的新表必须在所属模块登记为隔离表（`HospitalScopeContributor`），与医院无关的新表登记为全局表；漏登记会在执行 SQL 时报错。自动隔离对 SELECT 与 UPDATE / DELETE 都生效，"按 ID 读外院为空"是预期行为。
- 服务端校验是唯一安全边界；前端隐藏按钮只是为了体验。

**命名空间与存储**

- Redis 键一律以 `BisAppProperties.redisNamespace()` 为前缀；浏览器本地存储键一律以 `appKey()` 为前缀。
- 后端新增环境变量时同步 `deploy/run-backend.sh` 的 `APP_VARS`。
- 存储类型由 `BIS_STORE_TYPE` 决定（`redis` 默认，`memory` 仅单实例）。需要保存的小状态（计数、登记）一律走 `KeyValueStore`，不得直接注入 `RedisTemplate`；纯本地缓存直接用 Caffeine。
- 自定义会话仓库必须配 `@EnableSpringHttpSession`，Boot 4 不会代为注册会话过滤器。
- 多个配置档并存时后激活的覆盖先激活的；条件性设置用 `spring.config.activate.on-profile` 表达式，不依赖书写顺序。Redis 专属配置放 `application-network.yaml` 第二段（`network & !store-memory`）。

**达梦实测约束**

- `ALL_TAB_PRIVS`、`ALL_COL_COMMENTS` 等字典视图的列名与 OWNER 含义与 Oracle 有差异，查询前先探测。
- PL/SQL 块内不能有中文；写迁移脚本前先在临时探测表上验证 DDL 语法。
- 接口验收脚本里雪花 ID 必须按 JSON 字符串传递，按数字传递会被 jq 转成浮点数丢精度。

**本地验收方式**

- 改后端后：`./mvnw -q clean package` → `.tmp/restart-backend.sh` 重启 8080 → 跑对应 `.tmp/verify/gN-*.sh`。
- 要知道某个接口实际执行了几条 SQL，用 `.tmp/verify/g7-sqlcount.sh` 的做法（临时实例开 Mapper DEBUG 日志，统计请求前后的日志行数差）。
- 已有验收脚本（均在 `.tmp/verify/`，不入库）：`g1-escalation.sh`、`g2-hospital.sh`、`g3-privilege.sh`、`g4-refactor.sh`、`g5-session.sh`、`g6-store.sh`（约 10 分钟，会把 8080 临时换成内存模式，结束时恢复），公共函数在 `lib.sh`。表结构、权限或存储、会话相关代码有改动时全部复跑。
- 「配置到底生效没有」用探针脚本 `g6-probe.sh` / `g6-probe-redis.sh` 的做法：临时实例放开 actuator `env` 端点后读取实际取值与来源。

## 收尾状态（2026-12-06）

全量回归结果：

- 后端：`./mvnw -q -Pdm-it verify` 通过；单元测试 265 个（框架 82、系统 99、医院 13、科室 14、患者 23、员工 5、工作流 7、服务端 22），达梦集成测试 8 个；0 失败。
- 前端：`pnpm lint` / `pnpm typecheck` / `pnpm build` 均 0 error；`pnpm test:e2e` 4 个用例通过（dev、preview、8080 内置前端三种方式均验证过）。
- JDK 17 构建与运行通过；Chromium 109 生产构建冒烟 0 失败路由、0 控制台错误、0 个 5xx；构建产物无外链。
- 计划检查器：26 个目标中 24 个完成，剩余 G24（Windows 工具链，需用户在 Windows Server 实测）与 G26（Logo 定稿与界面截图，需用户确认）。

G24/G26 的确认材料：`deploy/packaging/windows/README.md`、`docs/summary/20261205/BIS底座技术审查与整改-Windows工具链篇-G24.md`、`.tmp/final-shots/`（截图与说明）、`.tmp/logo-candidates/index.html`（6 个候选）。
