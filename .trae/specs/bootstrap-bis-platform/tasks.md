# Tasks

- [x] Task 1: 建立仓库骨架与文档基线
  - [ ] SubTask 1.1: 创建目录 `backend/`、`web/`、`deploy/`、`docs/summary/`
  - [ ] SubTask 1.2: 编写 `.gitignore`（`node_modules`、`target`、`.tmp/`、`.env`、IDE 目录）
  - [ ] SubTask 1.3: 编写 `README.md`（定位、功能范围、技术栈与锁定版本、目录结构、快速开始、复制新系统指南、信创已验证与未验证范围、质量门禁、已知限制）
  - [ ] SubTask 1.4: 编写 `AGENTS.md`（纯文本引用 `~/.codex/AGENTS.md` 全局规则；记录采用《医疗软件开发规范》与《前端样式规范（vue-pure-admin）》、交付网络版、技术栈锁定版本、信创验证范围）
  - [ ] SubTask 1.5: 初始化 `docs/summary/INDEX.md`

- [x] Task 2: 部署环境与达梦校验
  - [ ] SubTask 2.1: 校验现有 `jeff-bis-dm8`、`jeff-bis-redis` 容器状态、版本、端口与连通性（disql 可登录）
  - [ ] SubTask 2.2: 记录从 `https://hub.docker.com/r/xuxuclassmate/dameng` 抓取的部署方式、默认账号口令注意事项、`ENABLE_BLOB_CMP_FLAG` 说明
  - [ ] SubTask 2.3: 编写 `deploy/docker-compose.yml`（达梦锁定 tag + Redis、数据卷持久化、端口仅绑 `127.0.0.1`）与 `.env.example`（口令占位，不提交真实口令）
  - [ ] SubTask 2.4: 记录现有达梦容器缺数据卷的问题与重建方案（需用户确认，不自动执行）
  - [ ] SubTask 2.5: 设计业务模式与账号：应用运行账号与迁移账号权限分离，口令从环境变量传入，不以 SYSDBA 运行业务

- [x] Task 3: 后端模块化单体骨架
  - [ ] SubTask 3.1: `bis-dependencies` BOM，锁定 Spring Boot 4.1.x、MyBatis-Plus 3.5.18（`mybatis-plus-spring-boot4-starter`）、Spring Session Data Redis、`com.dameng:DmJdbcDriver18`、`maven.compiler.release=17`；禁止 SNAPSHOT
  - [ ] SubTask 3.2: `bis-framework`：common（统一响应、异常、分页）、web、security、mybatis（DM 分页方言）、redis、audit
  - [ ] SubTask 3.3: `bis-server` 启动入口与 `application.yaml`、`application-network.yaml`
  - [ ] SubTask 3.4: 迁移器 + `bis_schema_version` 表 + `db/migration/dm/V1__init.sql`（按序执行、幂等、失败即停并保留现场）
  - [ ] SubTask 3.5: 启动自检（数据库连通、迁移状态、Redis 连通）

- [x] Task 4: 系统管理模块（认证、权限、审计）
  - [ ] SubTask 4.1: 用户、角色、权限码、用户与授权医院绑定
  - [ ] SubTask 4.2: 登录、登出、Redis 会话、BCrypt 密码、失败锁定（次数与时长可配置）、返回具体失败原因
  - [ ] SubTask 4.3: 服务端权限码校验（`@PreAuthorize`）作为唯一安全边界
  - [ ] SubTask 4.4: 审计：登录成功与失败、权限变更、患者数据查看 / 修改 / 删除；普通用户不可改删审计记录
  - [ ] SubTask 4.5: 初始化管理员的安全设置方式（环境变量或一次性初始化），仓库无默认弱口令

- [x] Task 5: 医院管理模块
  - [ ] SubTask 5.1: 达梦 DDL（医院表、`COMMENT ON` 注释、编码唯一约束、索引）
  - [ ] SubTask 5.2: DO / Mapper / Service / Controller / VO
  - [ ] SubTask 5.3: 分页列表、条件查询、新增、编辑、启用 / 停用、逻辑删除
  - [ ] SubTask 5.4: 服务端按用户授权医院过滤

- [x] Task 6: 科室管理模块
  - [ ] SubTask 6.1: 达梦 DDL（科室表、`hospital_id` + 院内编码唯一、上级科室）
  - [ ] SubTask 6.2: 树形查询、CRUD、启用 / 停用、逻辑删除
  - [ ] SubTask 6.3: 上级科室防环校验

- [x] Task 7: 患者管理模块
  - [ ] SubTask 7.1: 达梦 DDL（患者表、`hospital_id` + 院内患者编号与证件号唯一）
  - [ ] SubTask 7.2: 分页列表、条件查询（姓名 / 编号 / 证件号 / 手机号）、新增、编辑、详情、逻辑删除
  - [ ] SubTask 7.3: 敏感字段列表脱敏，查看完整值需权限
  - [ ] SubTask 7.4: 查看、修改、删除写入审计

- [x] Task 8: 前端基座搭建
  - [ ] SubTask 8.1: 安装 pnpm（Node ≥ 22.22 已具备），以 vue-pure-admin 7.0.0 完整模板建立 `web/`，提交 `pnpm-lock.yaml`
  - [ ] SubTask 8.2: 移除 mock 服务与演示数据，清理模板示例页面
  - [ ] SubTask 8.3: 落实目录与组件约定（`Bis*` 前缀、`api` + http 封装、`router/modules`、`store/modules`）
  - [ ] SubTask 8.4: 主题与配色：仅 Element Plus 令牌与 Tailwind 语义类；`platform-config.json` 的 `Title` 与 `EpThemeColor`；favicon 同步替换
  - [ ] SubTask 8.5: Cookie 会话与用户快照、hash 路由、路由守卫（未登录跳 `/login` 带 redirect、权限码不足跳 403）
  - [ ] SubTask 8.6: 菜单图标在 `offlineIcon.ts` 注册

- [x] Task 9: 登录页与品牌
  - [ ] SubTask 9.1: 设计 `web/public/logo.svg`（字母 BIS + 医疗元素，配色与 `EpThemeColor` 一致）
  - [ ] SubTask 9.2: 全屏内联医疗语义 SVG 背景，颜色全部使用 `--el-color-*` 令牌并适配暗色模式
  - [ ] SubTask 9.3: 居中卡片（品牌行、`label-position="top"` 表单、错误提示区、登录按钮、底部说明行）
  - [ ] SubTask 9.4: 失败展示服务端具体原因；不预填账号；移除手机登录 / 二维码 / 注册 / 忘记密码入口

- [x] Task 10: 业务页面
  - [ ] SubTask 10.1: 医院管理页
  - [ ] SubTask 10.2: 科室管理页（树形）
  - [ ] SubTask 10.3: 患者管理页（脱敏列 + 详情）
  - [ ] SubTask 10.4: 系统管理页（用户、角色、审计日志）
  - [ ] SubTask 10.5: 首页 / 欢迎页

- [x] Task 11: 质量门禁与验收
  - [ ] SubTask 11.1: `pnpm lint`、`pnpm typecheck`、`pnpm build` 均 0 error
  - [ ] SubTask 11.2: Playwright 冒烟：登录 + 遍历全部菜单路由，无控制台错误、无 5xx，保留截图
  - [ ] SubTask 11.3: `mvn test` 通过，后端启动自检通过
  - [ ] SubTask 11.4: 检查页面与组件无十六进制色值（品牌资产与图表色配置除外）
  - [ ] SubTask 11.5: 固定视口截图并由人工确认观感

- [x] Task 13: 修复联调发现的缺陷（验收新增）
  - [ ] SubTask 13.1: 后端逻辑删除与唯一索引冲突导致 500（医院/科室/患者/用户重复「新增→删除→再新增→再删除」时撞 `(业务编码, DELETED)` 唯一约束，且未捕获 `DuplicateKeyException`）→ 必须返回明确中文错误而非 500，并在达梦上实测选定可行方案
  - [ ] SubTask 13.2: 前端隐藏模板遗留的「异常页面」菜单（403/404/500 不应作为菜单项对所有用户可见）
  - [ ] SubTask 13.3: 前端修正患者/科室列表在 1440 视口下状态列被固定操作列遮挡的问题

- [ ] Task 12: 总结、提交与推送
  - [ ] SubTask 12.1: 编写 `docs/summary/20261205/<任务中文名>.md`（日期、关联提交或计划、状态、未决事项）并在 `INDEX.md` 追加一行
  - [ ] SubTask 12.2: 检查无口令、无临时文件、无 `node_modules` 与 `target`
  - [ ] SubTask 12.3: 提交并推送至 `origin/main`

# Task Dependencies

- Task 2 depends on Task 1
- Task 3 depends on Task 1、Task 2
- Task 4 depends on Task 3
- Task 5 depends on Task 4
- Task 6 depends on Task 5
- Task 7 depends on Task 5
- Task 8 depends on Task 1（可与 Task 3～Task 7 并行）
- Task 9 depends on Task 8
- Task 10 depends on Task 5、Task 6、Task 7、Task 8
- Task 11 depends on Task 9、Task 10
- Task 13 depends on Task 10
- Task 12 depends on Task 11、Task 13
