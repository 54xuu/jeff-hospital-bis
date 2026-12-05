# BIS 医院基础信息系统

医院场景的 ruoyi-vue-pro：一套可直接**复制并定制**的公共功能底座，内含认证、权限、审计与医院 / 科室 / 患者三个公共业务模块。

## 项目定位

医院类系统都要重复开发医院、科室、患者等公共功能。BIS 把这些公共能力沉淀成底座：

- **底座部分**（认证、会话、RBAC、审计、统一响应、分页、达梦适配、前端框架与布局）稳定不变；
- **业务模块**（医院 / 科室 / 患者）可按项目增删；
- 新系统通过**复制本仓库代码**并替换品牌与配置点得到，而不是 fork 后长期合并。

BIS 自身也是一个可运行的完整系统（网络版），可直接用于医院基础信息管理。

## 功能范围

| 模块 | 内容 |
| --- | --- |
| 系统管理 | 登录认证（先验密码再报停用、按账号与 IP 双维度失败锁定）、用户、角色（权限树）、权限码、授权医院、个人中心与密码策略（复杂度 / 有效期 / 历史）、数据字典、审计日志（含 IP 与耗时、Excel 导出）、在线用户与强制下线、定时任务与执行日志、登录日志 |
| 医院管理 | 医院主数据（编码 / 名称 / 等级 / 性质 / 地址 / 电话 / 床位数），增删改仅超管；删除前统计科室、患者、授权用户引用 |
| 科室管理 | 科室树、院内唯一编码、类型（字典）、上级科室防环；有下级时禁止删除 |
| 患者管理 | 患者档案（姓名 / 拼音码 / 性别 / 生日 / 年龄 / 证件 / 手机 / 民族 / 婚姻 / 职业 / 工作单位 / 血型 / 联系人三项），身份证校验位与手机号校验，列表脱敏、编辑提交脱敏值时保留原值 |
| 员工管理 | 院内职工档案（工号同院唯一、科室、职称、职务、岗位、资质），拼音码检索，账号可关联员工带出显示名 |
| 审核工作流 | 通用流程引擎：流程定义（多级、任一/全部通过、角色或指定人、禁自审）、提交/通过/批量通过/驳回/撤回、待办/已办/我发起的、流转历史；乐观锁防重复审核 |
| 检验报告（示例） | 可删除的示例模块：申请单、报告与明细，接入审核流程；演示业务模块如何接入工作流 |

安全基线：密码 BCrypt 哈希 + 密码策略；会话存 Redis（单机部署可用 `BIS_STORE_TYPE=memory` 改存进程内存，不依赖 Redis）、前端 Cookie（HttpOnly、SameSite），不把 token 写入 localStorage；服务端权限码校验（`@PreAuthorize`）是唯一安全边界；登录失败按账号与 IP 双维度锁定；授权快照本地缓存 60 秒、变更后下一个请求即生效；患者数据的查看 / 修改 / 删除与权限变更均写审计（含客户端 IP、耗时与失败原因）。

医院是全系统顶层维度：科室、患者、员工、流程实例与任务都携带 `hospital_id`，由 MyBatis 拦截器自动追加授权医院条件（未登记的表述执行时报错），业务层的显式校验作为兜底与友好报错。

## 技术栈与锁定版本

| 层次 | 选型 | 版本 |
| --- | --- | --- |
| 语言 | Java | 17（`maven.compiler.release=17`，本机 JDK 21 编译运行） |
| 框架 | Spring Boot | 4.1.3（锁定，禁止 SNAPSHOT） |
| 安全 | Spring Security + Spring Session（Redis 或进程内存） | 随 BOM（Security 7.1.3、Session 4.1.2） |
| ORM | MyBatis-Plus（`mybatis-plus-spring-boot4-starter`） | 3.5.18 |
| 数据库 | 达梦 DM8，驱动 `com.dameng:DmJdbcDriver18` | 驱动 8.1.3.140；实例 8.1.2.128 |
| 会话 / 缓存 | Redis（可选，默认）；进程内缓存 Caffeine（内存模式与本地缓存） | Redis 7.4-alpine；Caffeine 随 BOM |
| 构建 | Maven Wrapper（`backend/mvnw`） | Maven 3.9.9 |
| 前端基座 | vue-pure-admin | 7.0.0 |
| 前端 | Vue 3 + TypeScript + Vite + Element Plus | 随模板锁定 |
| 包管理 | pnpm（Node ≥ 22.22、pnpm ≥ 11） | 随模板锁定 |

不引入注册中心、配置中心、网关、消息队列、Elasticsearch、Kubernetes。

## 目录结构

```
jeff-hospital-bis/
├── AGENTS.md                 项目规则（与全局规则叠加生效）
├── README.md
├── .gitignore
├── backend/                  Java 模块化单体（Maven 多模块，单进程）
│   ├── bis-dependencies/     BOM，锁定全部依赖版本
│   ├── bis-framework/        底座：common / web / security / mybatis / redis / audit
│   ├── bis-module-system/    底座：认证、用户、角色、权限码、审计
│   ├── bis-module-hospital/  业务：医院管理
│   ├── bis-module-dept/      业务：科室管理
│   ├── bis-module-patient/   业务：患者管理
│   └── bis-server/           唯一启动入口，application.yaml + application-network.yaml
├── web/                      vue-pure-admin 7.0.0 前端
│   ├── public/               platform-config.json、logo.svg、favicon
│   └── src/{layout,router/modules,store/modules,api,components,style,views}
├── deploy/                   本地部署：docker-compose.yml、.env.example、sql/、init-db.sh
└── docs/summary/             项目总结（YYYYMMDD/<任务中文名>.md）与 INDEX.md
```

groupId `com.jeff.bis`，包名 `com.jeff.bis.<module>`。

## 快速开始

### 1. 起达梦与 Redis

默认使用 Redis 保存会话。小规模单机部署可不装 Redis：在 `deploy/.env` 设置 `BIS_STORE_TYPE=memory`，后端只需要 JDK 与达梦（见 `deploy/README.md` 第 5 节「存储类型」）。

```bash
cd deploy
cp .env.example .env        # 填入自己的口令，.env 不提交仓库
/home/xujian/bin/docker-compose up -d
```

本机没有 `docker compose` 插件，使用独立命令 `/home/xujian/bin/docker-compose`（v2.39.3）。详见 `deploy/README.md`。

### 2. 初始化库账号

```bash
cd deploy
./init-db.sh                # 幂等，重复执行不报错、不清空数据
```

脚本用 SYSDBA 建模式 `BIS`、建应用运行账号 `BIS_APP`（仅 DML）与迁移账号 `BIS_MIG`（可 DDL）。口令从 `.env` 读取，不写入 SQL 文件、不打印到日志。

### 3. 起后端（8080）

后端敏感配置全部来自环境变量，口令没有默认值，缺失时启动失败并给出中文提示：

```bash
cd backend
./mvnw -q clean package
cd .. && deploy/run-backend.sh
```

`run-backend.sh` 只把 `deploy/.env` 中应用运行所需的变量导出给后端进程，SYSDBA 口令不会进入后端环境；详见 `deploy/README.md`。

**jar 内置前端（推荐的最小部署方式）**：

```bash
cd web && pnpm build
cd ../backend && ./mvnw -q -Pweb clean package   # dist 会打进 jar 的 BOOT-INF/classes/static
cd .. && deploy/run-backend.sh                    # 浏览器直接访问 http://服务器:8080
```

内置前端时 `web/.env.production` 的 `VITE_PUBLIC_PATH` 必须是 `/`，与后端默认的 `server.servlet.context-path`（空）一致；
若要部署在子路径（如 `/bis/`），`VITE_PUBLIC_PATH` 与 `server.servlet.context-path` 必须同时改成 `/bis/`，
或继续用 Nginx 前置并自行配置转发。

启动自检覆盖数据库连通、迁移状态与 Redis 连通（`memory` 模式不校验 Redis）。

### 4. 起前端（8848）

```bash
cd web
pnpm install
pnpm dev
```

浏览器访问 `http://localhost:8848`，未登录会跳转 `/login` 并带 redirect 参数。

## 基于 BIS 复制新系统的指南

复制本仓库后按下面四步改，避免出现「新壳 + 旧页面」的半迁移状态。

### 1. 目录取舍

| 目录 | 处理 |
| --- | --- |
| `backend/bis-dependencies`、`bis-framework`、`bis-module-system`、`bis-server` | **底座，保留**。只改配置与包名，不改结构 |
| `backend/bis-module-hospital`、`bis-module-dept`、`bis-module-patient` | **可增删**。新系统不需要的模块直接删除，并同步删除 `bis-server` 的依赖声明与 `web/src/router/modules` 对应菜单 |
| `web/src/layout`、`web/src/components`、`web/src/style`、`web/src/api`（http 封装） | **底座，保留** |
| `web/src/views`、`web/src/router/modules`、`web/src/api`（业务接口） | **按新系统重写** |
| `deploy/` | 保留，改 `.env.example` 变量前缀与 `init-db.sh` 里的模式名 |

新增业务模块时：后端新建 `bis-module-xxx`（包名 `com.jeff.bis.xxx`），前端新建 `web/src/views/xxx` 与 `web/src/router/modules/xxx.ts`，菜单带 `meta: { title, permission }`。

### 2. 必须同步替换的依赖

这三处是耦合点，漏改会出现「页面能打开但请求 401 / 菜单空白 / 组件报错」：

- **请求层**：`web/src/api` 下的 http 封装（Cookie 会话、401 跳登录、统一错误提示）必须整体沿用，不要换回 token 存 localStorage 的写法；
- **权限判断**：前端 `permission` / `hasPerm` 与后端 `@PreAuthorize` 权限码必须同源，权限码命名与路由 `meta.permission` 一起改；
- **共享组件**：统一 `Bis*` 前缀的组件（`web/src/components/Bis*`）随底座保留，新页面复用而不是另起一套。

### 3. 品牌与配置点

| 配置点 | 位置 | 说明 |
| --- | --- | --- |
| 应用标识 | 后端环境变量 `BIS_APP_KEY` 与 `web/public/platform-config.json` 的 `AppKey` | 两处必须相同。派生会话 Cookie 名、Redis 键前缀与浏览器本地存储键；同一浏览器域或同一 Redis 下部署多个系统时必须各不相同（小写字母开头，2～32 位） |
| 系统名称 / 浏览器标题 | `web/public/platform-config.json` 的 `Title` | 登录页与浏览器标题都取这里 |
| 主题色 | `web/public/platform-config.json` 的 `EpThemeColor` | 必须与 logo 配色一致 |
| logo | `web/public/logo.svg` | 字母 BIS + 医疗元素，配色跟随 `EpThemeColor` |
| favicon | `web/public/favicon.ico` | 与 logo 同步替换 |
| 后端配置 | `backend/bis-server/src/main/resources/application.yaml`、`application-network.yaml` | 数据源、Redis、会话、锁定策略 |

### 4. 复制后自检

`pnpm lint`、`pnpm typecheck`、`pnpm build` 全绿；`./mvnw test` 通过；起后端后逐个菜单点一遍，确认没有指向已删除模块的路由与接口。

## 离线交付（Linux）

```bash
deploy/packaging/build-package.sh                # 组装 bis-<版本>-linux.tar.gz
# 目标机上：
tar -xzf bis-1.0.0-linux.tar.gz && cd bis && ./bin/install.sh --prefix /opt/bis
```

安装包已含 jar（前端内置）、安装/升级/备份/恢复脚本、systemd 与 Nginx 模板；详见 `deploy/packaging/linux/README.md`。

## 信创适配与验证范围

目标组合：麒麟等国产 Linux（x86_64、ARM64）、国产 JDK 17、达梦 DM8、国产浏览器。

**已验证**（本机实测）：

- Ubuntu x86_64 + **JDK 17**（`/usr/lib/jvm/java-17-openjdk-amd64`，17.0.21.1）全量构建并通过登录冒烟；JDK 21 亦可编译运行；
- 达梦 DM8 容器（`xuxuclassmate/dameng:20251203`，DM8 V8 8.1.2.128，`COMPATIBLE_MODE=0` 原生模式）连通、disql 可登录、账号与模式初始化脚本实测通过；
- Redis 7.4 容器连通；`BIS_STORE_TYPE=memory` 不依赖 Redis 的内存模式实测通过；
- **浏览器最低版本：Chromium 109**（Playwright 1.29 自带的 Chromium 109.0.5414.46 实测：生产构建下登录并逐个访问全部菜单路由，无控制台错误、无 5xx；截图见 `.tmp/legacy-browser/shots/`）。Chromium 109 对应 Chrome 109、Edge 109，覆盖 Win7 内核上限；
- 构建产物无外链：`dist` 中检索 `api.iconify.design`、`iconify.design`、`fonts.googleapis`、`cdn.jsdelivr`、`unpkg.com`、`cdnjs` 均为 0 处。

**未验证**（不得当作已支持）：

- 麒麟等国产 Linux 发行版；
- ARM64 架构；
- 国产 JDK（已在 OpenJDK 17 上验证，国产 JDK 未实测）；
- 国产浏览器（360、奇安信、UOS 浏览器等未实测；Chromium 109 内核的浏览器按此基线推断可用，但未实测）。

> 说明：能够在 Linux 上运行**不等于**已取得信创认证，也不等于满足全部国产化要求。上述未验证项需要目标环境实测后才能声明支持。

## 质量门禁

前端：

```bash
cd web
pnpm lint        # 0 error
pnpm typecheck   # 0 error
pnpm build       # 0 error
pnpm test:e2e    # 冒烟：登录 + 全部菜单路由，无控制台错误、无 5xx，保留截图
```

后端：

```bash
cd backend
./mvnw test      # 通过；启动自检覆盖数据库连通、迁移状态、Redis 连通（memory 模式不校验 Redis）
# 达梦集成测试（独立的测试模式 BIS_IT，不影响业务数据）
cd ../deploy && ./init-db.sh --test
cd ../backend && set -a && . ../deploy/.env && set +a && ./mvnw -q -Pdm-it verify
# JDK 17 交付构建（含内置前端）
cd ../web && pnpm build
cd ../backend && JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./mvnw -q -Pweb clean package
```

`pnpm test:e2e` 支持 `E2E_SERVER=preview`（生产构建）与 `E2E_BASE_URL=http://127.0.0.1:8080`（jar 内置前端）。
视觉验收以固定视口截图加人工确认为准，不以代理指标替代。

## 已知限制

- 本次只交付**网络版**（达梦 + 服务器 + 浏览器多终端）；单机版（SQLite）为后续可选。
- 本次只维护**达梦 DM8** 脚本；MySQL 脚本为后续可选。
- 未纳入本次范围：患者数据导出、logo 白色透明版、多实例高可用、Windows 工具链实测（脚本已交付，待用户实测）。
- 达梦实例当前 `COMPATIBLE_MODE=0`，DDL 必须使用达梦原生语法，不使用 MySQL 专有语法；表与字段注释使用 `COMMENT ON`。
- 本地达梦与 Redis 由 `deploy/docker-compose.yml` 管理（容器 `bis-dm8`、`bis-redis`，均挂命名卷，数据持久）；部署细节与备份恢复见 `deploy/README.md`。

## 致谢

本项目的架构与前端基座参考了以下开源项目，在此致谢：

- [ruoyi-vue-pro](https://github.com/YunaiV/ruoyi-vue-pro)：后台 RBAC、数据权限与工作流的产品化思路参考（本项目未引入其代码，按自身模块化单体与达梦适配重新实现）；
- [vue-pure-admin](https://github.com/pure-admin/vue-pure-admin)：前端基座（7.0.0），本项目在其上做了去语言切换、离线图标、品牌与菜单重组等裁剪。

## 许可

见仓库根目录 `LICENSE`。
