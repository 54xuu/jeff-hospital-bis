# BIS 底座技术审查整改实施计划

- 任务标题：整改BIS底座安全缺陷并补齐基础能力
- 创建日期：2026-12-05
- 项目目录：`/home/xujian/cdbox/jeff-hospital-bis`
- 实现分支：`main`（远端 `origin`，逐目标提交并推送）

## 需求

**背景**：BIS 是后续所有收费项目的公共底座，底座出问题会传导到每个交付。按附录 A（原始开发 prompt）做技术总监级审查后，发现 3 个安全漏洞、一批设计与功能缺陷，以及与「医院场景的 ruoyi-vue-pro」定位之间的能力缺口，需要一次性整改到位。

用户已确认的范围：
1. 新增：数据字典、个人中心与密码策略、员工管理、运维监控（在线用户、登录日志、Excel 导出、定时任务）、审核工作流。
2. 审核工作流 = 通用引擎 + 内置检验报告示例模块（示例可删除）。
3. 医院数据范围：自动隔离拦截器 + 现有显式校验双保险。
4. Redis 由必选改为可选。
5. 交付工具链 Linux 与 Windows 都做。

硬性约束：不删业务数据，不删不重建容器；口令不入库；依赖版本锁定且禁 SNAPSHOT；不引入注册中心、网关、消息队列。

## 决策表

| 问题 | 结论 | 理由 |
|---|---|---|
| 医院数据隔离 | MP `DataPermissionInterceptor` 自动追加 `HOSPITAL_ID IN (...)`，未注册的表直接报错；显式校验保留 | 用户确认；新模块漏写过滤也不会跨院泄露 |
| Redis | `BIS_STORE_TYPE` 取 redis 或 memory，各两套实现 | 用户确认；小部署只需 JDK 与达梦 |
| 审核工作流 | 自研轻量引擎，不引入 Flowable | 报告审核只需多级、任一或全部通过、驳回、撤回；外部引擎重且难审计 |
| 认证与菜单 | 保持 Cookie 会话、权限码与静态菜单 | 现方案正确，问题在命名空间与性能 |
| 密码用语 | 界面与提示统一「密码」，「口令」只用于安全文档 | 现状混用 |
| 表命名 | 底座 `SYS_`，流程 `WF_`，业务域表不加前缀 | `BIS_` 只覆盖 3 张表，复制改名后失去意义 |
| 前端基座 | 保持 vue-pure-admin 7 与 Tailwind v4，去掉英文语言包与在线图标 | 最低浏览器版本以 Chromium 109 实测为准 |
| 部署形态 | jar 内置前端静态资源，Nginx 可选 | 最小部署只需 JDK 与达梦 |
| 验证范围 | 本机实测 JDK 17 与 Chromium 109；麒麟、ARM64、国产 JDK、国产浏览器只出验证清单 | 本机没有这些环境，不得写成已验证 |

## 现状事实

核实日期：2026-12-05

- 代码：4 个提交，工作区干净，与 `origin/main` 同步；迁移已到 V6，脚本集中在 `backend/bis-server/src/main/resources/db/migration/dm/`。
- 运行：容器 `bis-dm8`、`bis-redis` healthy；旧容器 `jeff-bis-redis` 已停止未删除；后端 jar 在 8080 运行（pid 2865805，JDK 21 启动）；Vite 8848 未启动。
- 工具：`/usr/lib/jvm/java-17-openjdk-amd64`（17.0.21.1）与 JDK 21 均已安装；Node v24.18.0；Maven Wrapper 3.9.9。
- 参考：`~/Downloads/github/vue-pure-admin`（7.0.0）、`~/Downloads/github/ruoyi-vue-pro`（2026.11）。
- 已读源码确认的问题定位：
  - 提权：`SysUserServiceImpl` 的 create、update、resetPassword 与 `SysRoleServiceImpl` 的 create、update 没有授权上限；`updateByBody`、`deleteByQuery` 是无人调用的重复端点。
  - 医院越权：`HospitalServiceImpl.update/delete` 只校验绑定关系，删除不查依赖。
  - 权限过宽：`DatabaseMigrator.grantDml` 与 `deploy/sql/00_init_schema.sql` 给应用账号全表 DML。
  - 性能：`SecuritySnapshotServiceImpl.loadLoginUser` 每个请求查库 5～6 次，`RefreshLoginUserFilter` 对所有请求生效。
  - 命名空间：`BIS_SESSION`、`bis:session`、`bis:login:*`、`bis-user-info` 硬编码。
  - 审计：医院、科室写操作没有 `@BisAudit`；`AuditRecord` 不记 IP；`errorType` 未落库；`PatientServiceImpl.page` 每次翻页记一条。
  - 前端：`views/patient/index.vue` 的下拉与日期控件未设 100% 宽；Tailwind 4.3.3、Vite 8.3.4（`build.target: es2015`，无 legacy 插件）；`IconifyIconOnline` 仍全局注册；README 没有致谢。

## 审查结论（问题 → 目标）

| 类别 | 主要发现 | 目标 |
|---|---|---|
| 安全漏洞 | 用户与角色管理可提权；医院可被绑定用户改名删除；应用账号可改删审计表 | G1～G3 |
| 设计与功能缺陷 | 每请求多次查库取权限；会话滑动过期无保证；Cookie 与 Redis 前缀硬编码；医院和科室无审计、审计不记 IP、翻页即记审计；删科室下级自动升级；无个人中心；表单控件宽度与列表溢出；前后端枚举不一致 | G5、G7、G9、G10、G12、G18、G19 |
| 缺失能力 | 字典、员工、运维监控、审核工作流 | G11、G13～G16 |
| 需求偏差 | 相对「医院场景的 ruoyi-vue-pro」只做了用户、角色、权限码、审计；README 缺致谢 | G11～G16、G25 |
| 用词 | 密码与口令混用；`SYS_` 与 `BIS_` 表前缀混用；性别等用英文编码 | G4、G10～G12 |
| 信创 | 缺离线安装、升级、备份工具链；建库依赖 docker exec；Tailwind v4 与 Win7 内核（Chromium 109）的兼容未验证；只在 Ubuntu 加 JDK 21 上跑过 | G21～G24 |
| 视觉 | logo 小尺寸发糊；首页空壳；真人素材头像；语言切换与在线图标残留 | G17～G19、G26 |
| 工程 | 迁移脚本集中在 bis-server；重复端点；`.env` 变量名与后端不一致 | G4 |

## 技术实现

- 设计基准：界面以 vue-pure-admin 官方 demo 与《前端样式规范（vue-pure-admin）》为准，固定视口 1440×900 截图验收。
- 后端脚本从 V7 起连续编号，达梦原生语法加 `COMMENT ON`；每个模块的脚本放本模块 `src/main/resources/db/migration/dm/`，跨模块脚本留 `bis-server`。
- 新表若带 `HOSPITAL_ID`，必须在 `HospitalScopeTables` 注册为隔离表，全局表显式注册。
- 新权限码必须幂等写入 `SYS_PERMISSION`，并登记到审计动作字典。
- 审核工作流通过 `FlowBizHandler` SPI 接入业务；业务模块依赖 `system` 与 `flow` 两个底座模块，不互相依赖。
- 前端新页面统一用 `Bis*` 组件与 composables，颜色只用 Element Plus 令牌。

## 目标列表

- [x] G1 授权上限守卫
  - 开发：`bis-module-system` 新增 `GrantGuard`。非超管可授予的角色与权限码不得超过自己持有的权限集合，不得授予 `*:*:*`，不得改内置 `super_admin`，被管理用户的医院与角色须在自己范围内。`SysUserServiceImpl`、`SysRoleServiceImpl` 的写操作全部接入；新增 `GET /api/system/role/grantable`，角色页与用户页只展示可授予项。
  - 验收：`cd backend && ./mvnw -q test -pl bis-module-system -am` 通过且新增 6 条提权用例；`.tmp/verify/g1-escalation.sh` 中非超管的提权请求全部返回 403。
  - 提交：`fix: 增加用户与角色管理的授权上限守卫`
  - 依赖：无
- [x] G2 医院管理边界
  - 开发：`HospitalServiceImpl` 增删改仅超管可执行；删除前经 `system.spi.HospitalReferenceChecker`（科室、患者及后续模块实现）统计引用，有引用返回 409。`UserHospitalService` 增加 `requireActiveHospital`，`assertHospitalAccess` 同时校验医院存在且未删除，写入类操作还要求医院启用。
  - 验收：`./mvnw -q test` 通过；`.tmp/verify/g2-hospital.sh` 断言医院管理员改名与删除为 403、有下级的医院删除为 409、已删除医院下新建科室被拒。
  - 提交：`fix: 收紧医院管理边界并校验医院有效性`
  - 依赖：G1
- [x] G3 审计表最小权限
  - 开发：`DatabaseMigrator.grantDml` 与 `00_init_schema.sql` 改为权限矩阵：`SYS_AUDIT_LOG` 仅 SELECT、INSERT，`BIS_SCHEMA_VERSION` 仅 SELECT，其余表全 DML；初始化脚本幂等回收已多授的权限。
  - 验收：`.tmp/verify/g3-privilege.sh` 断言应用账号改删审计表被拒、插入成功；`cd deploy && ./init-db.sh` 重复执行通过。
  - 提交：`fix: 应用账号对审计表与版本表改为最小权限`
  - 依赖：G2
- [x] G4 工程整理
  - 开发：V2～V5 移入各模块目录，V1 与跨模块的 V6 留在 `bis-server`；V7 把 `BIS_HOSPITAL/BIS_DEPT/BIS_PATIENT` 改名为 `HOSPITAL/DEPT/PATIENT`（含索引、约束、注释、`@TableName`）；删除 4 个重复端点；`.env.example` 的 `BIS_REDIS_DB` 改为 `BIS_REDIS_DATABASE`；新增 `deploy/run-backend.sh` 只导出应用所需变量；`/api/health` 匿名只返回 `status`；校验和不一致默认即停。
  - 验收：本地库 `BIS_SCHEMA_VERSION` 含 V7；`./mvnw -q test` 与 `pnpm test:e2e` 通过。
  - 提交：`refactor: 迁移脚本归位并统一表命名与接口`
  - 依赖：G3
- [x] G5 命名空间与会话过期
  - 开发：新增 `BIS_APP_KEY`（默认 `bis`），派生 Cookie 名、Redis 与缓存前缀；`platform-config.json` 增 `AppKey`，驱动前端本地存储键与命名空间。实测会话滑动过期，不生效则调整 `save-mode` 或在请求时刷新最后访问时间。
  - 验收：`.tmp/verify/g5-session.sh` 在 `BIS_SESSION_TIMEOUT=1m` 的临时实例上断言登录后 40 秒、80 秒访问 `/me` 为 200，150 秒后为 401，且 Cookie 名为 `<APP_KEY>_SESSION`。
  - 提交：`fix: 应用命名空间可配置并保证会话滑动过期`
  - 依赖：G4
- [x] G6 Redis 可选
  - 开发：新增 `BIS_STORE_TYPE`。会话（`MapSessionRepository`）、登录锁定、缓存、会话登记各提供 redis 与 memory 两套实现；`RequiredEnvironmentConfiguration`、`StartupSelfCheck`、`.env.example`、部署文档按类型条件化。
  - 验收：`BIS_STORE_TYPE=memory` 且不配 Redis 口令可启动并登录，`pnpm test:e2e` 通过；切回 redis 后回归通过。
  - 提交：`feat: Redis 改为可选并增加内存实现`
  - 依赖：G5
- [x] G7 授权快照缓存
  - 开发：`SecuritySnapshotServiceImpl` 加 Caffeine 本地缓存（60 秒）；用户、角色、权限、医院绑定变更时主动失效。
  - 验收：`./mvnw -q test` 通过，新增用例断言同一用户 20 次请求只加载 1 次、变更后下一次请求即生效。
  - 提交：`perf: 缓存登录用户授权快照`
  - 依赖：G6
- [x] G8 自动隔离与达梦集成测试
  - 开发：`bis-framework` 增加 `DataPermissionInterceptor` 与 `HospitalDataPermissionHandler`，按 `HospitalScopeTables` 给隔离表追加授权医院条件；未注册的表直接报错；超管与无登录态的任务不过滤。`init-db.sh --test` 建独立测试模式 `BIS_IT`；`bis-server` 增加 `*IT` 测试与 Maven profile `dm-it`，每次先清空该模式再跑全量迁移。
  - 验收：`cd backend && set -a && . ../deploy/.env && set +a && ./mvnw -q -Pdm-it verify` 通过，覆盖非超管只见授权医院、按 ID 读外院为空、未注册表报错、超管不限。
  - 提交：`feat: 医院数据自动隔离与达梦集成测试`
  - 依赖：G7
- [x] G9 审计增强与异常处理
  - 开发：V8 给 `SYS_AUDIT_LOG` 增加操作者 ID、客户端 IP、终端、医院、错误类型、耗时；医院与科室写操作接入 `@BisAudit`（后续模块在各自目标内接入）；去掉 `PatientServiceImpl.page` 的审计；切面移到事务之外，失败原因落库；`AuditLogVO` 去掉重复字段；`GlobalExceptionHandler` 补 405、缺参、类型不匹配；校验消息固定为中文。
  - 验收：`./mvnw -q test` 通过；`.tmp/verify/g9-audit.sh` 断言翻页不产生审计、改科室产生含 IP 的审计、错误方法返回 405。
  - 提交：`feat: 完善审计字段与覆盖范围并补齐异常处理`
  - 依赖：G8
- [x] G10 登录加固、密码策略与个人中心
  - 开发：`AuthServiceImpl` 先验密码再报停用，增加按 IP 的失败计数；新增 `bis.security.password`（长度、复杂度、有效期 90 天、历史次数、重置后强制改密）；V9 给 `SYS_USER` 增加强制改密、密码更新时间、最近登录时间，新增 `SYS_USER_PASSWORD_HISTORY`；提供 `/api/system/auth/password` 与 `/profile`；前端新增个人中心页与强制改密跳转，界面与提示统一用「密码」。
  - 验收：`./mvnw -q test` 通过；`.tmp/verify/g10-password.sh` 断言弱密码 400、首次登录被引导改密、旧密码错误 400、改密后旧密码不能登录。
  - 提交：`feat: 密码策略与个人中心`
  - 依赖：G9
- [x] G11 数据字典
  - 开发：V10 新增 `SYS_DICT_TYPE`、`SYS_DICT_DATA` 与 CRUD、缓存；种子含性别、证件类型、科室类型、医院等级、医院性质、民族、婚姻、职业、血型、审计动作、模块名称，编码在实施时核对卫生信息数据元值域代码；前端 `BisDictSelect`、`BisDictTag`、`useDict` 与字典管理页。
  - 验收：`./mvnw -q test` 与 `pnpm test:e2e` 通过；字典页停用一项后对应业务下拉即时消失。
  - 提交：`feat: 数据字典`
  - 依赖：G10
- [x] G12 业务模块修正
  - 开发：V11 把性别等枚举迁为字典编码；患者增加拼音码、民族、婚姻、职业、工作单位、血型、联系人三项，后端用 TinyPinyin 生成拼音码，列表返回年龄，校验身份证校验位与手机号，更新时提交值为掩码则保留原值，敏感列加宽；科室有下级时禁止删除；科室类型、医院等级、医院性质改字典。
  - 验收：`./mvnw -q test`、`./mvnw -q -Pdm-it verify`、`pnpm test:e2e` 通过。
  - 提交：`fix: 完善医院科室患者模块`
  - 依赖：G11
- [x] G13 员工管理
  - 开发：新增 `bis-module-staff`（V12 `STAFF`：院内工号、姓名、拼音码、性别、科室、职称、职务、岗位类别、资质、状态）；`SYS_USER` 增可选 `STAFF_ID`；前端员工页与 `BisStaffSelect`。
  - 验收：`./mvnw -q test` 与 `pnpm test:e2e` 通过；用户页选员工后显示名自动带出。
  - 提交：`feat: 员工管理模块`
  - 依赖：G12
- [x] G14 运维监控
  - 开发：V13 新增 `SYS_JOB`、`SYS_JOB_LOG` 与 `BisJobHandler`，内置审计清理任务，用迁移账号连接执行；在线用户列表与强制下线；登录日志页；`ExcelExportUtil`（FastExcel，版本核实后锁进 BOM）与审计导出。
  - 验收：`./mvnw -q test` 通过；`.tmp/verify/g14-ops.sh` 断言强退后对方下次请求 401、导出文件可解析、立即执行任务产生日志。
  - 提交：`feat: 在线用户登录日志导出与定时任务`
  - 依赖：G13
- [x] G15 审核工作流引擎
  - 开发：新增底座模块 `bis-module-flow`（V14 `WF_DEFINITION/WF_NODE/WF_INSTANCE/WF_TASK`，后两表带 `HOSPITAL_ID` 并注册为隔离表）。`FlowService` 提供提交、批量通过、驳回、撤回、待办、已办、我的发起、流转历史；`FlowBizHandler` SPI；节点支持任一通过或全部通过、按权限码或指定人、禁止自审、驳回到发起人或上一节点；用乐观锁防重复审核。前端流程中心、流程定义页、`BisFlowTimeline`、`BisFlowActionBar`。
  - 验收：`./mvnw -q test` 通过，含状态机与并发审核用例；`./mvnw -q -Pdm-it verify` 通过。
  - 提交：`feat: 通用审核工作流引擎`
  - 依赖：G14
- [x] G16 检验报告示例模块
  - 开发：新增 `bis-module-lab-sample`（V15 `LAB_APPLY/LAB_REPORT/LAB_REPORT_ITEM`），实现 `lab_report` 的 `FlowBizHandler`；报告工作台页支持录入、提交审核、通过、驳回、批量审核、查看流转记录；README 标注为可删除示例。
  - 验收：`pnpm test:e2e` 新增报告流转用例通过；`.tmp/verify/g16-flow.sh` 走通提交→驳回→再提交→审核通过→撤回。
  - 提交：`feat: 检验报告审核示例模块`
  - 依赖：G15
- [x] G17 品牌配置点与 Logo 候选
  - 开发：按 logo-generator 流程出不少于 6 个 SVG 候选与对比页；`platform-config.json` 增加副标题、登录页脚注、版权方；`index.html` 改 `zh-CN`、加载色改品牌色；`build/info.ts` 启动横幅改为本产品。
  - 验收：`pnpm lint && pnpm typecheck && pnpm build && pnpm test:e2e` 通过；候选页 `/home/xujian/cdbox/jeff-hospital-bis/.tmp/logo-candidates/index.html` 存在。
  - 提交：`style: 增加品牌配置点与 Logo 候选`
  - 依赖：G16
- [x] G18 布局清理与菜单重组
  - 开发：移除语言切换与 `en.yaml`，清理 189 个未用词条；移除 `IconifyIconOnline` 与未用的 iconfont、deep-chat 配置；头像改首字母头像；用户下拉增个人中心与修改密码；设置面板只留主题模式、主题色、灰色、色弱、水印、隐藏页签与页脚，水印默认显示当前用户姓名与账号；页脚显示年份、版权方、版本；菜单重组为首页、基础数据、检验示例、流程中心、系统管理。
  - 验收：`pnpm lint && pnpm typecheck && pnpm build` 0 error，`pnpm test:e2e` 通过；截图存入 `.tmp/final-shots/`。
  - 提交：`refactor: 清理模板残留并重组菜单`
  - 依赖：G17
- [x] G19 列表表单体验与工作台
  - 开发：`bis.scss` 统一弹窗内控件 100% 宽；`BisFormDialog` 支持两列；新增 `usePagedList`、`useHospitalOptions` 并重构现有页面；患者列表去掉地址列、增加年龄，1440 宽无横向滚动；角色页改权限树（全选、搜索）；审计页动作显示中文并增加 IP 列；首页改为工作台（待办数、快捷入口、系统信息）。
  - 验收：`pnpm test:e2e` 通过；固定视口截图存入 `.tmp/final-shots/`。
  - 提交：`style: 修复列表与表单体验并重做工作台`
  - 依赖：G18
- [x] G20 冒烟扩展与生产构建
  - 开发：`e2e/` 增加各模块增删改与报告流转用例；支持 `E2E_BASE_URL` 指向 `vite preview` 的生产构建。
  - 验收：`pnpm test:e2e` 在 dev 与 preview 两种模式下均通过。
  - 提交：`test: 增加业务流程冒烟`
  - 依赖：G19
- [x] G21 兼容性验证
  - 开发：JDK 17 全量构建并运行；在 `.tmp/legacy-browser/` 用 Playwright 1.29（Chromium 109）跑冒烟；不通过则用 PostCSS 降级 `color-mix()`、`oklch()` 并清理 Tailwind 默认调色板；浏览器支持清单写入 README。
  - 验收：`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./mvnw -q clean package` 成功且 JDK 17 启动后冒烟通过；Chromium 109 冒烟通过并留截图；构建产物中 `grep` 不到 `api.iconify` 等外链。
  - 提交：`fix: 明确最低浏览器版本并验证 JDK 17`
  - 依赖：G20
- [x] G22 jar 内置前端
  - 开发：`bis-server` 增 Maven profile `web`，打包时复制 `web/dist` 到 `static/`；Spring Security 放行静态资源；README 写明 `VITE_PUBLIC_PATH` 与 `server.servlet.context-path` 的对齐规则。
  - 验收：`E2E_BASE_URL=http://127.0.0.1:8080 pnpm test:e2e`（不启动 Vite）通过。
  - 提交：`feat: 后端 jar 内置前端静态资源`
  - 依赖：G21
- [ ] G23 Linux 交付工具链
  - 开发：`deploy/packaging/` 新增 `build-package.sh`（组装 jar、指定 JDK 目录与脚本为离线包）与 `linux/` 的 `install.sh`（检查系统、架构、端口、空间，建用户与目录，装 systemd 服务）、`upgrade.sh`、`backup.sh`、`restore.sh`、Nginx 与 HTTPS 模板、中文安装和升级说明；`deploy/db/native/` 提供原生达梦建库脚本，`init-db.sh` 支持本机 disql。
  - 验收：`--prefix /home/xujian/cdbox/jeff-hospital-bis/.tmp/it-install --no-systemd --port 8090` 走通安装→启动→升级→备份→恢复。
  - 提交：`feat: Linux 离线安装升级备份工具链`
  - 依赖：G22
- [ ] G24 Windows 交付工具链
  - 开发：`deploy/packaging/windows/` 新增 `install.ps1`、`upgrade.ps1`、`backup.ps1`、启停脚本、WinSW 服务模板与中文说明；WinSW 由用户预先放入 `third-party/`，安装过程不联网。
  - 验收：外部依赖：脚本与说明产物路径 `/home/xujian/cdbox/jeff-hospital-bis/deploy/packaging/windows/` 交用户在 Windows Server 实测确认，确认前保持未完成。
  - 提交：`feat: Windows 离线安装升级工具链`
  - 依赖：G23
- [ ] G25 文档与总结
  - 开发：README 重写，末尾致谢 ruoyi-vue-pro 与 vue-pure-admin，覆盖功能范围、部署、信创已验证与未验证范围、复制指南；`docs/notes/` 新增业务模块指南、工作流接入指南、信创验证清单；更新项目 `AGENTS.md`；补全 `docs/summary/20261205/BIS底座技术审查与整改.md`，含 Mermaid 图。
  - 验收：README 含两个开源项目地址；`grep -c "ruoyi-vue-pro\|vue-pure-admin" README.md` 大于 0。
  - 提交：`docs: 更新 README 与交付文档`
  - 依赖：G21, G23
- [ ] G26 视觉验收与品牌定稿
  - 开发：汇总固定视口截图（登录页明暗两套、工作台、各列表页与弹窗，1440×900）到 `.tmp/final-shots/`；按用户选定的候选替换 `logo.svg`、`favicon.ico` 并补 `logo-white.svg`；按反馈调整。
  - 验收：产物 `/home/xujian/cdbox/jeff-hospital-bis/.tmp/final-shots/` 与 `.tmp/logo-candidates/index.html` 交用户确认，确认后才勾选。
  - 提交：`style: 定稿品牌标识`
  - 依赖：G19, G25

## 全量回归

```bash
cd /home/xujian/cdbox/jeff-hospital-bis/backend && set -a && . ../deploy/.env && set +a && ./mvnw -q clean verify -Pdm-it
cd ../web && pnpm lint && pnpm typecheck && pnpm build && pnpm test:e2e
E2E_BASE_URL=http://127.0.0.1:8080 pnpm test:e2e
JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ../backend/mvnw -q clean package -f ../backend/pom.xml
git push origin main
```

## 风险与对策

- 目标多、周期长：按依赖顺序推进，每个目标独立提交，可跨会话续做；用户确认类目标（G24、G26）放在链尾，不阻塞其它目标。
- 自动隔离会改写 SQL：以达梦集成测试为准，显式校验保留作兜底。
- Chromium 109 不通过：先用 PostCSS 降级；仍不通过则把最低浏览器定为 Chromium 111 并写入 README，Win7 客户端改为配套浏览器。
- Windows 脚本本机跑不了：只做静态检查，由用户实测确认。
- V7 改表名在本地开发库执行，只改名不删数据；失败即停并保留现场。
- 新增依赖（Caffeine、TinyPinyin、FastExcel）：版本逐个在 Maven Central 核实后锁进 BOM。

## 不做

- 就诊记录、附件管理、通知公告、授权许可 License。
- 动态菜单、多租户、多实例高可用、单机版与 MySQL 脚本。
- 麒麟、ARM64、国产 JDK、国产浏览器的实机验证，只提供验证清单。

## 执行约定

- 首步：获批后先把本计划原样写入 `.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`，`--lint` 通过后再取目标。
- 执行方为任意 Agent 工具，收到「执行「任务标题」计划」即按本节推进，直到满足结束条件。
- 读现场：计划全文、项目 `AGENTS.md`、`git status`、`git log -10 --oneline`；无关改动不回滚、不提交。
- 取目标：`python3 ~/.agents/skills/jeff-plan/scripts/check_plan_completion.py --plan <计划绝对路径> --json --next`，按返回目标的「开发」与「验收」行推进。`next` 为空但仍有未完成目标时，说明被未完成依赖阻塞；能自己解开则继续，否则按「提问」处理。
- 开发：不删测试、不弱化断言、不跳过 hook、不换成更宽松的验收命令。
- 重启后端：改后端后重打包，停掉 8080 上的旧进程，用 `deploy/.env` 变量启动，不打印口令。
- 达梦：只做 V7 起的前向迁移与 `BIS_IT` 测试模式的清理；不删 `BIS` 模式数据，不动容器。
- 验收：执行「验收」行；失败则诊断、修复、重跑，不原样重复。需用户配合的验收保持未勾选，先做不依赖它的目标。
- 提交：只暂存本目标文件、计划文件与总结文件，禁止 `git add .` 与 `git add -A`；勾选与实现一起提交，尾注 `Plan: .jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`；有远端则推送，不强推、不覆盖他人改动。提交失败不得保留完成标记。
- 总结：每完成一个目标，向 `docs/summary/20261205/BIS底座技术审查与整改.md` 追加「发现 → 修复 → 验证」，首次创建时在 `INDEX.md` 追加一行；不写密钥与个人隐私。
- 提问：需要用户决策、信息、权限或外部操作时，说明受影响目标、问题、推荐选项；等待期间推进独立工作，不把未回复当同意。
- 结束条件（仅以下三种）：全部目标与验收完成、全量回归通过且检查器返回 0；用户明确暂停或取消；仅剩需用户提供的事项且已提出具体问题。
- 标题：宿主支持重命名会话时，用头部「任务标题」重命名。

## 验收清单

- [ ] G1～G23 的验收命令全部通过
- [ ] 全量回归命令通过
- [ ] Logo、菜单重组、列表与工作台截图经用户确认
- [ ] Windows 工具链经用户实测确认
- [ ] README 含两个开源项目致谢，项目 `AGENTS.md` 已更新
- [ ] 计划与总结已提交并推送
