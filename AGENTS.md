# BIS 项目规则

全局规则见 `~/.agents/AGENTS.md`（Windows：`%USERPROFILE%\.agents\AGENTS.md`），与本文件叠加生效。本文件只补充 BIS 的项目事实与开发约束，不替换全局规则；两者冲突时以当前用户要求和适用范围更具体的本文件约定为准，其余全局规则继续适用。

## 采用的规范

本项目为医疗软件项目，采用以下专项规范，后续相关开发按需读取对应文件：

- 《医疗软件开发规范》：公司 Java Web 医疗软件的通用、单机版与网络版开发规范。
- 《前端样式规范（vue-pure-admin）》：vue-pure-admin 基座、页面骨架、令牌用法、质量门禁与常见坑。

规范文件位于个人全局目录，不向本仓库提交指向个人目录的链接。新增医疗相关开发任务前先读取对应规范文件；文件缺失或无法读取时明确说明，不声称已执行。

## 实际交付版本

本次交付**网络版**（达梦 DM8 + 服务器 + 浏览器多终端）。单机版（SQLite）为后续可选，本次不做。

数据库脚本本次只维护达梦 DM8；MySQL 脚本为后续可选。

## 技术栈锁定版本

| 项 | 锁定值 |
| --- | --- |
| Java | 17（`maven.compiler.release=17`，本机用 JDK 21 编译运行） |
| Spring Boot | 4.1.3 |
| Spring Security / Spring Session Data Redis | 随 Spring Boot BOM（Security 7.1.3、Session 4.1.2） |
| MyBatis-Plus | 3.5.18（`mybatis-plus-spring-boot4-starter`） |
| 达梦驱动 | `com.dameng:DmJdbcDriver18` 8.1.3.140 |
| 达梦实例 | DM8 8.1.2.128（镜像 `xuxuclassmate/dameng:20251203`），`COMPATIBLE_MODE=0`（原生模式） |
| Redis | 7.4-alpine |
| 构建工具 | Maven Wrapper（`backend/mvnw`，锁定 Maven 3.9.9） |
| 前端基座 | vue-pure-admin 7.0.0（Vue 3 + TypeScript + Vite + Element Plus + pnpm） |

依赖版本一律锁定：禁止 SNAPSHOT、预览依赖与未锁定的 `latest`。

## 信创适配：已验证与未验证

目标组合：麒麟等国产 Linux（x86_64、ARM64）、国产 JDK 17、达梦 DM8、国产浏览器。

已验证（本机实测）：

- Ubuntu x86_64 + JDK 21 编译运行；
- 达梦 DM8 容器（`xuxuclassmate/dameng:20251203`，DM8 V8 8.1.2.128）连通、disql 可登录、账号与模式初始化脚本实测通过；
- Redis 7.4 容器连通。

未验证（不得当作已支持，也不得表述为已获信创认证）：

- 麒麟等国产 Linux 发行版；
- ARM64 架构；
- 国产 JDK；
- 国产浏览器。

文档、注释与对外说明中，「能够在 Linux 上运行」不等于「已取得信创认证」或「满足全部国产化要求」。

## 开发约定

### 后端

- 模块化单体，Maven 多模块，单一 Java 进程；groupId `com.jeff.bis`，包名 `com.jeff.bis.<module>`。
- 模块：`bis-dependencies`（BOM）、`bis-framework`、`bis-module-system`、`bis-module-hospital`、`bis-module-dept`、`bis-module-patient`、`bis-server`（唯一启动入口）。
- **模块边界**：`bis-framework` 与 `bis-module-system` 是底座，不随业务改动；`hospital` / `dept` / `patient` 是可增删的业务模块。业务模块不得反向依赖底座以外的其他业务模块。
- 不引入注册中心、配置中心、网关、消息队列、Elasticsearch、Kubernetes。
- 业务代码不出现数据库类型判断；达梦差异集中在 Mapper、分页方言与迁移脚本。
- 医院数据隔离：带 `HOSPITAL_ID` 的新表必须在所属模块的 `HospitalScopeContributor` 里登记为隔离表，与医院无关的新表登记为全局表；未登记的表执行 SQL 时直接报错。显式校验（`assertHospitalAccess` / `requireActiveHospital`）保留作兜底与友好报错。
- 集成测试：`deploy/init-db.sh --test` 清空并重建测试模式 `BIS_IT`，`./mvnw -Pdm-it verify` 在该模式上跑 `*IT`；不得把测试模式指向业务模式 `BIS`。
- 授权快照本地缓存 60 秒：改变用户角色/医院绑定、角色权限/启停的写操作必须调 `AuthorizationSnapshotCache.evictUser/evictRole`。
- 密码一律走 `PasswordManager`（策略 + 历史）；审计 `detail` 不写敏感信息；需要 DDL 或删除历史数据的运维动作走 `MigrationJdbc`（迁移账号）。
- 新增业务模块照 `bis-module-staff` 与 `docs/notes/业务模块开发指南.md`；接入审核照 `bis-module-lab-sample` 与 `docs/notes/工作流接入指南.md`。
- 数据库变更走受控迁移：`db/migration/dm/V<版本>__<描述>.sql` + 迁移器（`bis_schema_version` 表、按序执行、已执行版本幂等、失败即停并保留现场与错误日志）。禁止用 ORM 运行时自动建表 / 改表代替迁移。
- DDL 使用达梦原生语法，表与字段注释用 `COMMENT ON`；不使用数据库专有函数。
- 账号分离：应用运行账号只做 DML，迁移账号可 DDL；不以 SYSDBA 运行业务。

### 交付与验证

- 交付构建：`cd web && pnpm build` → `cd backend && JAVA_HOME=<jdk17> ./mvnw -q -Pweb clean package`（jar 内置前端）。
- 离线安装包：`deploy/packaging/build-package.sh`；安装与运维见 `deploy/packaging/linux/README.md`。
- 浏览器最低版本 Chromium 109（已实测）；麒麟/UOS、ARM64、国产 JDK、国产浏览器未实测，见 `docs/notes/信创验证清单.md`。

### 前端

- 目录约定：`web/src/{layout,router/modules,store/modules,api,components,style,views}`。
- 共享组件统一 `Bis*` 前缀。
- 颜色只用 Element Plus 设计令牌与 Tailwind 语义类；页面与组件不得写死十六进制色值，画布类图表色集中到单一配置文件。
- 菜单静态定义在 `src/router/modules/*.ts`，带 `meta: { title, permission }`；菜单图标在 `src/components/ReIcon/src/offlineIcon.ts` 注册。
- 默认 hash 路由；会话使用 Cookie，本地只存用户快照（`username` / `displayName` / `roleCodes` / `permissions`），不把 token 写入 localStorage。
- 列表用 `usePagedList`、医院下拉用 `useHospitalOptions`、字典用 `BisDictSelect` / `BisDictTag`；弹窗内控件宽度由全局样式统一，页面不要覆盖。
- 图标只用离线图标（`~icons/...` 或 `offlineIcon.ts`），不得引入在线图标/iconfont；只提供中文，不再加语言包。
- 交付离线可用：不使用 CDN、外链字体、远程图片与远程脚本；不使用模板 mock 服务与演示数据。

### 通用

- 临时文件与一次性测试脚本放项目根目录 `.tmp/`（已在 `.gitignore` 中），不提交仓库。
- **口令不入库**：仓库内不出现任何真实口令、令牌或个人隐私。部署口令只写在 `deploy/.env`（被忽略），仓库只提交 `deploy/.env.example` 占位值。
- 修改后台代码后按项目文档重启对应本地开发服务；涉及共享或生产环境时按用户授权范围执行。
- 计划只写 `.jeff/plans/`；总结写 `docs/summary/YYYYMMDD/<任务中文名>.md` 并在 `docs/summary/INDEX.md` 追加一行。

## 质量门禁

前端：

- `pnpm lint`、`pnpm typecheck`、`pnpm build` 均 0 error；
- `pnpm test:e2e` 冒烟覆盖登录与全部菜单路由，无控制台错误、无 5xx，并保留截图。

后端：

- `./mvnw test` 通过；
- 启动自检覆盖数据库连通、迁移状态与 Redis 连通。

视觉验收以固定视口截图加人工确认为准，不以代理指标替代。

## 部署相关事实

- 本机没有 `docker compose` 插件，使用独立命令 `/home/xujian/bin/docker-compose`（v2.39.3）。
- 本地达梦与 Redis 由 `deploy/docker-compose.yml` 管理：容器 `bis-dm8`（`xuxuclassmate/dameng:20251203`）与 `bis-redis`，均挂命名卷（`jeff-hospital-bis_bis_dm_data` / `_bis_dm_log` / `_bis_redis_data`），端口只绑 `127.0.0.1`，数据持久。
- 业务模式 `BIS`，属主为迁移账号 `BIS_MIG`；应用账号 `BIS_APP` 仅 `CREATE SESSION` + 逐表 DML；实例 `COMPATIBLE_MODE=0`（达梦原生模式）。
- 口令只在 `deploy/.env`（被忽略），仓库只提交 `deploy/.env.example`；后端启动需要先加载这些环境变量。
- 存储类型由 `BIS_STORE_TYPE` 决定：`redis`（默认）或 `memory`（仅单实例，只需 JDK 与达梦，后端重启后会话失效）。必须用环境变量开启；业务代码需要保存的小状态（计数、登记）一律走框架的 `KeyValueStore`，不得直接注入 `RedisTemplate`。`application-network.yaml` 第二段为 Redis 专属配置（`network & !store-memory`）。
- 旧容器 `jeff-bis-dm8`（无数据卷）已按用户确认在 `dexp` 备份后删除；`jeff-bis-redis` 已停止未删除。备份与恢复方式见 `deploy/README.md`。
- 任何脚本都不得自动删除或重建容器、不得删除业务数据；破坏性操作需用户确认。
