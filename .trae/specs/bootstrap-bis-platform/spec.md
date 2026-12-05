# 医院基础信息系统（BIS）底座初始化 Spec

## Why

医院类系统都要重复开发医院、科室、患者等公共功能。BIS 的定位是「医院场景的 ruoyi-vue-pro」：提供一套可直接复制定制的公共底座，内含认证、权限、审计与三个公共业务模块，前端基于 vue-pure-admin，后端为模块化单体，并适配达梦等信创环境。

## What Changes

- 新建仓库骨架：`README.md`、`AGENTS.md`、`.gitignore`、`backend/`、`web/`、`deploy/`、`docs/summary/`
- 后端：Java 17 + Spring Boot 4.1.x 模块化单体（Maven 多模块），Spring Security + Spring Session Data Redis 会话，MyBatis-Plus（spring-boot4-starter），达梦 DM8 驱动
- 公共模块：系统管理（认证 / 用户 / 角色 / 权限码 / 审计）、医院管理、科室管理、患者管理
- 达梦适配：DM 原生 DDL + 受控版本迁移器 + DM 分页方言 + 类型映射约定
- 前端：vue-pure-admin 7.0.0 完整模板，移除 mock 与演示数据，仅用 Element Plus 令牌配色，静态路由 + 权限码，hash 路由，Cookie 会话
- 登录页：全屏内联医疗语义 SVG 背景 + 居中卡片（沿用 jeff-agent 卡片风格），BIS 品牌 logo SVG
- 部署：`deploy/docker-compose.yml`（达梦 + Redis，数据卷持久化，口令外置）
- 质量门禁、复制定制指南、总结文档、提交并推送
- **BREAKING**：无（新建项目）

## Impact

- Affected specs：无既有 spec
- Affected code：全仓库新建。参考项目仅作只读参考，不复制其代码：
  - `~/Downloads/github/vue-pure-admin`（7.0.0 完整模板作为前端基座）
  - `~/Downloads/github/ruoyi-vue-pro`（仅借鉴模块分层、命名与注解惯例；其 Java 8 + Spring Boot 2.7.18 基线不采用）
  - `~/cdbox/jeff-agent`（仅借鉴登录卡片风格与内联 SVG 手法）

## ADDED Requirements

### Requirement: 仓库与文档基线

仓库 SHALL 提供 `README.md`、`AGENTS.md`、`.gitignore` 与 `docs/summary/INDEX.md`。

- `README.md` 覆盖：项目定位、功能范围、技术栈与锁定版本、目录结构、快速开始、基于 BIS 复制新系统的指南、信创适配与已验证范围、质量门禁、已知限制
- `AGENTS.md` SHALL 引用全局规则文件 `~/.codex/AGENTS.md`（以纯文本路径引用，不提交指向个人目录的可点击绝对路径链接），并记录：采用《医疗软件开发规范》与《前端样式规范（vue-pure-admin）》、实际交付版本（网络版）、技术栈锁定版本、信创已验证与未验证范围
- `.gitignore` 至少忽略 `node_modules`、`target`、`.tmp/`、`.env`、IDE 目录
- 总结文档遵循全局记忆协议：`docs/summary/YYYYMMDD/<任务中文名>.md`，文件头含日期、关联提交或计划、状态、未决事项

#### Scenario: 文档齐备且不泄露敏感信息
- **WHEN** 仓库初始化完成
- **THEN** `README.md` 与 `AGENTS.md` 存在且内容覆盖上述要点
- **AND** 仓库内不含真实口令、令牌或个人隐私

### Requirement: 后端模块化单体骨架

后端 SHALL 为模块化单体的 Maven 多模块工程，单一 Java 进程运行。

- 模块：`bis-dependencies`（BOM）、`bis-framework`、`bis-module-system`、`bis-module-hospital`、`bis-module-dept`、`bis-module-patient`、`bis-server`（唯一启动入口）
- groupId `com.jeff.bis`，包名 `com.jeff.bis.<module>`
- 编译目标 Java 17（`maven.compiler.release=17`），Spring Boot 4.1.x 稳定版并锁定版本；禁止 SNAPSHOT、预览依赖与未锁定的 `latest`
- 不引入注册中心、配置中心、网关、消息队列、Elasticsearch、Kubernetes
- 业务代码不出现数据库类型判断；达梦差异集中在 Mapper、方言与迁移脚本
- 提供 `application.yaml` 与独立网络版配置 `application-network.yaml`

#### Scenario: 单进程启动
- **WHEN** 启动 `bis-server`
- **THEN** 全部模块在同一进程内加载并可访问健康检查
- **AND** 依赖版本全部为锁定版本

### Requirement: 认证、会话与登录安全

系统 SHALL 提供基于 Spring Security 的登录认证与会话管理。

- 会话使用 Spring Session Data Redis 存储，前端使用 Cookie 会话（HttpOnly、SameSite），不把 token 写入 localStorage
- 密码使用 BCrypt 哈希；禁止明文口令、硬编码口令和隐藏万能账号
- 初始化管理员通过安全方式设置（环境变量或一次性初始化流程），仓库不提交默认弱口令
- 登录失败锁定：失败次数与锁定时长可配置，计数存 Redis
- 登录失败响应 SHALL 返回具体原因（如「账号锁定 15 分钟」「账号已停用」），禁止统一提示「用户名或密码错误」
- 登出 SHALL 使服务端会话失效

#### Scenario: 登录成功
- **WHEN** 用户提交正确的用户名与密码
- **THEN** 服务端建立 Redis 会话并下发 Cookie，前端进入首页

#### Scenario: 登录失败原因可见
- **WHEN** 用户连续输错密码达到配置次数
- **THEN** 响应与页面展示「账号锁定 N 分钟」
- **AND** 锁定期间正确密码也无法登录

### Requirement: 权限（RBAC）与服务端校验

系统 SHALL 提供用户、角色、权限码的 RBAC 授权，并在服务端校验。

- 用户可绑定授权医院；角色关联权限码集合
- 服务端以权限码校验（如 `@PreAuthorize`）作为唯一安全边界；前端菜单与按钮隐藏仅作体验优化
- 权限变更 SHALL 写入审计

#### Scenario: 越权访问被拒
- **WHEN** 无权限用户直接调用受保护接口
- **THEN** 服务端返回 403 且不返回业务数据

### Requirement: 关键操作审计

系统 SHALL 对关键行为记录审计日志。

- 审计范围：登录成功与失败、患者数据的查看 / 修改 / 删除、权限变更
- 审计记录包含操作者、时间、动作、对象及结果
- 普通用户 SHALL NOT 修改或删除审计记录；审计查询需授权
- 业务日志不输出密码、令牌及不必要的患者敏感信息

#### Scenario: 患者数据访问可追溯
- **WHEN** 用户查看或修改患者信息
- **THEN** 审计表新增一条含操作者、时间、动作、对象、结果的记录

### Requirement: 医院管理（多医院为顶层维度）

系统 SHALL 提供医院主数据管理，医院为全系统顶层维度。

- 字段：医院编码（唯一）、名称、等级、性质、地址、联系电话、床位数、排序、状态、备注
- 能力：分页列表、条件查询、新增、编辑、启用 / 停用、逻辑删除
- 科室、患者及后续业务表 SHALL 携带 `hospital_id`，并在服务端按用户授权医院过滤

#### Scenario: 医院隔离
- **WHEN** 用户仅被授权医院 A
- **THEN** 查询科室与患者时只返回医院 A 的数据，直接指定医院 B 的 ID 也无法读取

### Requirement: 科室管理

系统 SHALL 提供科室主数据管理。

- 字段：所属医院、科室编码（院内唯一）、名称、类型（临床 / 医技 / 行政 / 其他）、上级科室、负责人、排序、状态、备注
- 能力：树形列表、新增、编辑、启用 / 停用、逻辑删除
- 上级科室引用 SHALL NOT 形成环

#### Scenario: 阻止循环引用
- **WHEN** 将科室的上级设置为自身或其下级科室
- **THEN** 服务端拒绝并返回明确错误

### Requirement: 患者管理

系统 SHALL 提供患者主数据管理。

- 字段：所属医院、患者编号（院内唯一）、姓名、性别、出生日期、证件类型与证件号（院内唯一）、手机号、地址、医保号、状态、备注
- 能力：分页列表、条件查询（姓名 / 编号 / 证件号 / 手机号）、新增、编辑、详情、逻辑删除
- 敏感字段（证件号、手机号、地址）在列表中 SHALL 默认脱敏展示；查看完整值需权限
- 查看、修改、删除 SHALL 写入审计

#### Scenario: 列表脱敏
- **WHEN** 用户打开患者列表
- **THEN** 证件号、手机号以脱敏形式展示

#### Scenario: 唯一性冲突
- **WHEN** 同一医院内新增重复的患者编号或证件号
- **THEN** 服务端拒绝并返回明确错误

### Requirement: 达梦 DM8 适配与受控迁移

后端 SHALL 以达梦 DM8 为目标数据库完成适配，而非仅替换 JDBC URL。

- 驱动使用 `com.dameng:DmJdbcDriver18`（Maven Central，锁定版本）
- DDL 使用达梦原生语法（当前实例 `COMPATIBLE_MODE=0`），不使用 MySQL 专有语法；表与字段注释使用 `COMMENT ON`
- 分页使用 MyBatis-Plus 的 DM 方言；明确主键、布尔、时间、金额的类型映射；不使用数据库专有函数
- 数据库变更纳入版本管理：版本化脚本 `db/migration/dm/V<版本>__<描述>.sql` + 迁移器（`bis_schema_version` 表、按序执行、已执行版本幂等、失败即停并保留现场与错误日志）
- 禁止使用 ORM 运行时自动建表或改表代替受控迁移
- 应用运行账号与迁移账号权限分离；不以 SYSDBA 运行业务

#### Scenario: 首次迁移
- **WHEN** 迁移器在空库上启动
- **THEN** 按序执行全部脚本并记录版本，应用随后可正常启动

#### Scenario: 迁移失败中止
- **WHEN** 某个迁移脚本执行失败
- **THEN** 迁移器停止后续步骤、保留原始数据与错误日志，应用启动失败并可诊断

#### Scenario: 重复启动不重复执行
- **WHEN** 应用在同一库上再次启动
- **THEN** 已执行的版本不再执行，也不重复插入初始数据

### Requirement: 信创适配边界与如实记录

项目 SHALL 明确信创目标组合并如实记录验证状态。

- 目标组合：麒麟等国产 Linux（x86_64、ARM64）、国产 JDK 17、达梦 DM8、国产浏览器
- 文档与 `AGENTS.md` SHALL 区分「已验证」与「未验证」范围
- 不得把「能够在国产 Linux 上运行」表述为已取得信创认证或满足全部国产化要求

#### Scenario: 验证状态如实标注
- **WHEN** 查阅 README 或 AGENTS.md
- **THEN** 可看到已验证组合与仍有限制的组合，且不含未验证即宣称兼容的表述

### Requirement: Docker 部署（达梦 + Redis）

项目 SHALL 提供可重复的本地部署方式。

- `deploy/docker-compose.yml` 定义达梦（`xuxuclassmate/dameng`，锁定 tag）与 Redis，数据卷持久化，端口仅绑定 `127.0.0.1`
- 口令等敏感项通过 `.env` 提供，仓库只提交 `.env.example`
- 文档记录从 `https://hub.docker.com/r/xuxuclassmate/dameng` 抓取的部署方式、默认账号口令注意事项与 `ENABLE_BLOB_CMP_FLAG` 说明
- 现有 `jeff-bis-dm8` 容器无数据卷（数据不持久）：SHALL 校验并记录问题与重建方案；重建需用户确认，不自动删除现有容器或数据

#### Scenario: 一键起环境
- **WHEN** 在干净主机上复制 `.env.example` 为 `.env` 并执行 compose 启动
- **THEN** 达梦与 Redis 启动且数据目录挂载到宿主机卷

#### Scenario: 不覆盖已有数据
- **WHEN** 重复执行启动脚本
- **THEN** 已有业务数据不被清空或覆盖

### Requirement: 前端基座

前端 SHALL 以 vue-pure-admin 7.0.0 完整模板为基座。

- 使用 pnpm（模板要求 Node ≥ 22.22、pnpm ≥ 11），提交 `pnpm-lock.yaml`
- 移除模板 mock 服务与演示数据；交付离线可用，不使用 CDN、外链字体、远程图片与远程脚本
- 目录约定：`web/src/{layout,router/modules,store/modules,api,components,style,views}`；共享组件统一 `Bis*` 前缀
- 颜色只用 Element Plus 设计令牌与 Tailwind 语义类；页面与组件不得写死十六进制色值，画布类图表色集中到单一配置文件
- 菜单静态定义在 `src/router/modules/*.ts`，带 `meta: { title, permission }`；菜单图标在 `src/components/ReIcon/src/offlineIcon.ts` 注册
- 默认 hash 路由；会话使用 Cookie，本地只存用户快照（`username` / `displayName` / `roleCodes` / `permissions`）
- 页面骨架：根节点 `class="page"`（padding 20px），布局层 `.main-content` 外边距为 0；列表页为页头 + `el-card`（工具栏 + 表格 + 分页）；弹窗表单统一标题、宽度与按钮

#### Scenario: 折叠菜单图标可见
- **WHEN** 侧边栏折叠
- **THEN** 一级菜单图标正常显示，不出现空白

#### Scenario: 无硬编码色值
- **WHEN** 扫描 `web/src` 下的页面与组件
- **THEN** 不出现十六进制颜色字面量（品牌资产文件与图表色配置文件除外）

### Requirement: 登录页与品牌

登录页 SHALL 为全屏医疗语义 SVG 背景加居中卡片。

- 背景为内联 SVG（医院建筑、十字、心电波形、科室与患者卡片等医疗语义），颜色全部引用 `--el-color-primary-*` 等令牌，随主题色与暗色模式自适应；不使用 `public/*.svg` 外部引用方式（该方式无法继承页面 CSS 变量）
- 居中卡片沿用 jeff-agent 风格：品牌行（BIS logo + 系统名称 + 副标题）、`label-position="top"` 的用户名与密码、错误提示区、登录按钮、底部说明 / 版权行
- 不预填演示账号；不保留手机登录、二维码、注册、忘记密码等无关入口
- 系统名称与浏览器标题取自 `public/platform-config.json` 的 `Title`，favicon 同步替换
- 品牌标识：`web/public/logo.svg`，以字母 BIS 结合医疗元素设计，配色与 `EpThemeColor` 一致

#### Scenario: 登录页渲染
- **WHEN** 未登录访问系统
- **THEN** 跳转 `/login` 并带 redirect 参数，页面展示全屏医疗背景、居中卡片与 BIS 品牌标识

#### Scenario: 主题切换自适应
- **WHEN** 切换主题色或暗色模式
- **THEN** 背景 SVG 与卡片配色随之变化，无写死色值导致的失配

#### Scenario: 失败原因展示
- **WHEN** 登录失败
- **THEN** 页面展示服务端返回的具体原因

### Requirement: 质量门禁

交付 SHALL 通过以下门禁。

- 前端：`pnpm lint`、`pnpm typecheck`、`pnpm build` 均 0 error；`pnpm test:e2e` 冒烟覆盖登录与全部菜单路由，无控制台错误、无 5xx，并保留截图
- 后端：`mvn test` 通过；启动自检覆盖数据库连通、迁移状态与 Redis 连通
- 视觉验收以固定视口截图加人工确认为准，不以代理指标替代

#### Scenario: 门禁全通过
- **WHEN** 执行上述命令
- **THEN** 全部通过且冒烟截图产物保留

### Requirement: 复制定制能力

底座 SHALL 支持「复制代码定制新系统」的使用方式。

- 模块边界清晰：`bis-framework` 与 `bis-module-system` 为底座，`hospital` / `dept` / `patient` 为可增删的业务模块
- 品牌与配置点集中：`platform-config.json`（`Title`、`EpThemeColor`）、logo、系统名称、模块依赖清单
- README 提供复制新系统指南：目录取舍、配置替换点、必须同步替换的依赖（请求层、权限判断、共享组件），避免「新壳 + 旧页面」的半迁移状态

#### Scenario: 指南可照做
- **WHEN** 开发者按 README 复制出新系统
- **THEN** 能明确知道哪些目录保留、哪些可删、哪些配置必须替换

### Requirement: 提交与推送

任务完成 SHALL 提交并推送到远端。

- 提交内容不含口令、临时文件、`node_modules` 与 `target`
- 同一次提交带上 `docs/summary` 总结文档并更新 `INDEX.md`

#### Scenario: 推送成功
- **WHEN** 全部任务与门禁完成
- **THEN** 改动提交并推送至 `origin/main`，且提交历史中无敏感信息

## MODIFIED Requirements

无（新建项目）。

## REMOVED Requirements

无（新建项目）。

## 决策说明与未决事项

- **Spring Boot 版本**：选择项为「Java 17 + Spring Boot 3.x」，但 Spring Boot 3.5.x 的 OSS 支持已于 2026-06 结束，4.1.x 为当前维护版本，且 MyBatis-Plus 3.5.13+ 提供 `mybatis-plus-spring-boot4-starter`。因此采用 **Spring Boot 4.1.x + Java 17**（Java 17 基线不变）。若必须严格使用 3.x，请说明。
- **交付版本**：本次只做网络版（达梦 + 服务器 + 浏览器多终端）。单机版（SQLite）为后续可选。
- **数据库范围**：本次只维护达梦 DM8 脚本；MySQL 脚本为后续可选。
- **未纳入本次范围**：患者数据导出、logo 白色透明版、多实例高可用。
- **待用户确认**：现有 `jeff-bis-dm8` 容器缺数据卷，重建（带持久化）需用户确认后执行。
