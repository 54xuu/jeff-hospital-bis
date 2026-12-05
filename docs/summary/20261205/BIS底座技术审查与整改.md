# BIS 底座技术审查与整改

- 日期：2026-12-05
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（26 个目标，逐个提交，提交尾注带计划路径）
- 状态：进行中（已完成 G1～G4；其余目标按依赖顺序推进，进度以计划文件的勾选框为准）
- 未决事项：
  - G24 Windows 交付工具链需用户在 Windows Server 上实测确认，确认前保持未完成
  - G26 Logo 定稿与界面截图需用户确认，确认前保持未完成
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

## G1 授权上限守卫

### 发现

用户与角色管理的写操作没有授权上限，持有 `system:user:save` 或 `system:role:save` 的普通管理员可以把自己提升为超级管理员：

- 新建或编辑用户时可以直接授予内置 `super_admin` 角色；
- 新建或编辑角色时可以直接授予 `*:*:*`；
- 可以按 ID 修改、停用、删除超级管理员，或重置其密码后冒用登录；
- 可以给用户授权自己范围外的医院。

前端的角色下拉与权限码勾选也没有过滤，全部可选项都会展示。

### 修复

- 新增 `GrantGuard`（`bis-module-system`）。非超级管理员受以下约束，违反即返回 403：
  - 可授予的角色：角色权限码全部在自身权限集合内，且不是内置 `super_admin`；
  - 可授予的权限码：必须在自身权限集合内，永不含 `*:*:*`；
  - 可授权的医院：必须在自身授权医院内；
  - 可管理的用户：其现有角色的权限码与授权医院不超出自身范围；
  - 可编辑或删除的角色：现有权限码不超出自身权限集合，内置 `super_admin` 仅超级管理员可管理。
- `SysUserServiceImpl` 的 `create`、`update`、`delete`、`updateStatus`、`resetPassword` 与 `SysRoleServiceImpl` 的 `create`、`update`、`delete` 全部在修改数据之前调用守卫。
- 顺带补上两个缺口：编辑用户时不能再把自己停用（此前只有启停接口有此限制）；权限码、角色、医院的校验顺序调整为先校验授权上限再查数据存在性。
- 新增 `GET /api/system/role/grantable`（登录即可访问），返回当前用户可授予的角色与权限码。
- 前端：角色页的权限码勾选只列可授予项，无权管理的角色隐藏编辑、停用、删除按钮并显示「无权管理」；用户页的角色下拉改用可授予角色，列表中的角色显示为「名称（编码）」。

```mermaid
flowchart TD
  A[写操作入口] --> B{当前用户是超级管理员?}
  B -- 是 --> Z[放行，不做限制]
  B -- 否 --> C{操作类型}
  C -- 授予角色 --> D[角色权限码 ⊆ 自身权限 且 不是 super_admin]
  C -- 授予权限码 --> E[权限码 ⊆ 自身权限 永不含 *:*:*]
  C -- 授权医院 --> F[医院 ⊆ 自身授权医院]
  C -- 管理用户 --> G[目标用户角色权限 ⊆ 自身权限 且 医院 ⊆ 自身范围]
  C -- 编辑或删除角色 --> H[不是 super_admin 且 角色现有权限 ⊆ 自身权限]
  D -- 不满足 --> X[403 中文提示]
  E -- 不满足 --> X
  F -- 不满足 --> X
  G -- 不满足 --> X
  H -- 不满足 --> X
  D -- 满足 --> Z
  E -- 满足 --> Z
  F -- 满足 --> Z
  G -- 满足 --> Z
  H -- 满足 --> Z
```

### 验证

- 单元测试：`cd backend && ./mvnw -q test -pl bis-module-system -am` 通过，新增 31 条用例（`GrantGuardTest` 14、`SysRoleServiceImplTest` 9、`SysUserServiceImplTest` 8），其中提权拒绝用例 17 条；全量 `./mvnw -q clean package` 92 条测试通过。
- 接口验收：`.tmp/verify/g1-escalation.sh`（临时脚本，不入库）以一个只有用户与角色管理权限的院区管理员身份发起 12 条提权请求，全部返回 403：
  - 新建用户并授予 `super_admin`、把自己改为 `super_admin`；
  - 新建角色并授予 `*:*:*`、授予自己没有的审计查看；
  - 修改内置 `super_admin`、修改或删除权限高于自己的角色；
  - 重置超级管理员密码、停用、修改资料、删除超级管理员；
  - 给院内员工授权范围外的医院。
- 同一脚本确认：范围内的正常操作（修改员工、重置员工密码、新建权限不超过自身的角色）返回 200；非超管的可授予项不含 `super_admin`、`*:*:*` 与范围外权限；脚本创建的临时医院、角色、用户已全部清理。
- 前端：`pnpm lint`、`pnpm typecheck` 0 error；`pnpm test:e2e` 2 条冒烟用例通过（登录与全部菜单路由，无控制台错误、无 5xx）。

### 设计说明

- 同权限级别的用户可以互相管理（例如重置同角色同事的密码）。这不构成提权：操作者本来就已具备同等权限。若业务上需要禁止，应通过拆分角色实现，而不是在守卫里加规则。
- 守卫比较的是「生效权限」，即启用角色解析出的权限码。被停用角色携带的权限不计入自身范围，因此不能借助停用角色把权限转授他人。

## G2 医院管理边界

### 发现

医院是全系统顶层维度，但管理边界过松，也没有有效性校验：

- 绑定了医院的普通用户只要持有 `hospital:save` / `hospital:delete`，就能改名、停用甚至删除这家医院；
- 删除医院不检查下面是否还有科室、患者或授权用户，留下指向已删除医院的孤儿数据；
- 可以把用户绑定到不存在或已删除的医院 ID，接口返回成功，用户的医院范围实际形同虚设（接口验收时由脚本误传错误 ID 暴露）；
- 医院停用后仍可在其下新建科室与患者，「停用」没有业务含义。

### 修复

- `HospitalServiceImpl` 的新增、编辑、启停、删除仅超级管理员可执行，其余返回 403。
- 新增扩展点 `system.spi.HospitalReferenceChecker`；删除医院前汇总各模块在该医院下未删除的数据，有引用返回 409 并列出明细（如「科室 3 条、患者 12 条、授权用户 2 条」）。科室、患者、用户授权三个模块各自实现，医院模块不反向依赖业务模块。
- `UserHospitalService`：`assertHospitalAccess` 同时校验医院存在且未删除（404）；新增 `requireActiveHospital`，写入类操作要求医院启用（409）。科室与患者的增删改、启停全部改用它，读取仍只用 `assertHospitalAccess`。
- 给用户授权医院时逐个校验医院存在且未删除。
- `HospitalBrief` 增加 `status`；前端医院页的新增、编辑、启停、删除按钮只对超级管理员显示，`utils/auth.ts` 增加 `isSuperAdmin()`。

```mermaid
flowchart TD
  A[删除医院请求] --> B{超级管理员?}
  B -- 否 --> X403[403]
  B -- 是 --> C[汇总 HospitalReferenceChecker]
  C --> D{存在引用?}
  D -- 是 --> X409[409 列出「科室 N 条、患者 N 条、授权用户 N 条」]
  D -- 否 --> E[逻辑删除]
  F[科室 / 患者写入请求] --> G{在授权医院范围内?}
  G -- 否 --> X403
  G -- 是 --> H{医院存在且未删除?}
  H -- 否 --> X404[404]
  H -- 是 --> I{医院启用?}
  I -- 否 --> X409b[409 医院已停用]
  I -- 是 --> Z[放行]
```

### 验证

- 单元测试：`./mvnw -q test` 通过，全量 111 条（本目标新增 19 条）：院区管理员改医院 403、带业务数据的医院删除 409 且明细只列有数据的引用方、停用医院可读不可写、已删除医院 404、绑定不存在医院被拒。
- 接口验收：`.tmp/verify/g2-hospital.sh`（临时脚本，不入库）15 项断言全部通过：医院管理员改名、停用、删除均为 403；删除仍有科室、患者、授权用户的医院均为 409；停用医院下新建科室 409 且科室树仍可读；已删除医院下新建科室 404；无业务数据的医院可删除。
- 前端：`pnpm lint`、`pnpm typecheck` 0 error，`pnpm test:e2e` 2 条冒烟用例通过。

### 给后续任务的注意事项

- 新增带 `HOSPITAL_ID` 的业务表时，必须在本模块实现 `HospitalReferenceChecker` 并登记为 Spring Bean，否则该医院可以被静默删除。
- 新增模块的写入类操作统一调用 `requireActiveHospital`，读取用 `assertHospitalAccess`。
- 接口验收脚本里雪花 ID 必须按 JSON 字符串传递（`["2129..."]`），按数字传递会被 jq 转成浮点数而丢失精度，G1 脚本已同步修正并复跑通过。

## G3 审计表最小权限

### 发现

应用运行账号 `BIS_APP` 对全部 11 张表都拥有 `SELECT`、`INSERT`、`UPDATE`、`DELETE`：

- 审计日志表 `SYS_AUDIT_LOG` 可被应用账号改写或删除。一旦应用出现 SQL 注入或越权漏洞，攻击者可以抹除审计痕迹，审计就失去了兜底作用；
- 迁移版本表 `BIS_SCHEMA_VERSION` 可被应用账号写入，存在伪造迁移状态、跳过后续迁移的风险。

授权有两个来源，都是无差别授予全部 DML：`deploy/init-db.sh`（SYSDBA 执行）和后端迁移器 `DatabaseMigrator.grantDml`（迁移账号每次启动执行）。

### 修复

- 建立最小权限矩阵，作为唯一口径：

  | 表 | 应用账号权限 | 原因 |
  | --- | --- | --- |
  | `SYS_AUDIT_LOG` | `SELECT`、`INSERT` | 审计只追加 |
  | `BIS_SCHEMA_VERSION` | `SELECT` | 只由迁移账号写入 |
  | 其余表 | 完整 DML | 正常业务读写 |

- 迁移器每次启动按矩阵授予，并回收迁移账号此前多授的权限。用旧版本脚本初始化的库，升级后会自动收敛到最小权限；
- `00_init_schema.sql` 的授权同步块改为同一矩阵，并回收 SYSDBA 授出的多余权限；`init-db.sh` 增加「已回收权限」的中文提示；
- `deploy/README.md` 同步更新矩阵、达梦错误码与两条实测约束。

```mermaid
flowchart LR
  S[SYSDBA] -- init-db.sh --> M{最小权限矩阵}
  G[BIS_MIG 迁移账号] -- 每次启动 grantDml --> M
  M --> A[SYS_AUDIT_LOG 只增不改]
  M --> V[BIS_SCHEMA_VERSION 只读]
  M --> O[其余表 完整 DML]
  A --> P[BIS_APP 应用账号]
  V --> P
  O --> P
```

### 验证

- 单元测试：`./mvnw -q test` 通过，全量 117 条（本目标新增 6 条矩阵用例）。
- `cd deploy && ./init-db.sh` 连续执行两次均成功，输出「已按最小权限矩阵授予应用账号」。
- 接口验收：`.tmp/verify/g3-privilege.sh`（临时脚本，不入库）16 项断言全部通过。以应用账号经 disql 实测：
  - 审计表：查询、追加允许；修改（`-5503`）、删除（`-5502`）被拒；
  - 版本记录表：查询允许；修改、删除、写入（`-5501`）被拒；
  - 普通表：查询、修改允许；
  - 授权视图与矩阵一致；登录一次后审计记录由 387 增至 388，说明业务审计写入不受影响；
  - 探测性写入全部在事务内执行并回滚，审计表未残留探测行。

### 达梦实测约束（踩坑记录）

- `ALL_TAB_PRIVS` 的列名是 `OWNER`，不是 Oracle 的 `TABLE_SCHEMA`。首版按 Oracle 写法导致后端启动失败，已修正；
- PL/SQL 块内不能出现中文（包括注释），disql 在 POSIX locale 下报 `-2007` 语法错误，块内注释必须用 ASCII；
- 对象权限按授权人各记一行：SYSDBA 与迁移账号分别授权后，同一权限会出现两行。因此回收多余权限必须两边都做。

### 给后续任务的注意事项

- 新增「只追加」或「只读」表时，同时修改 `DatabaseMigrator.TABLE_PRIVILEGES` 与 `00_init_schema.sql` 的授权同步块；
- 审计清理等需要修改或删除受限表的操作，必须使用迁移账号的独立连接，不能走应用数据源（G14 的审计清理任务按此实现）。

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
