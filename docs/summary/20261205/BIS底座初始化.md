# BIS 底座初始化

- 日期：2026-12-05
- 关联提交或计划：规格与任务见 `.trae/specs/bootstrap-bis-platform/`（`spec.md` / `tasks.md` / `checklist.md`）；代码提交见 git log
- 状态：已完成（网络版底座，可复制定制新系统）
- 未决事项：
  - 登录页与各业务页观感需人工确认（截图在 `.tmp/final-shots/`、`.tmp/pages/`、`web/test-results/screenshots/`，`.tmp/` 不入库）
  - 信创未验证项：麒麟等国产 Linux、ARM64、国产 JDK、国产浏览器
  - 旧容器 `jeff-bis-redis` 已停止未删除，确认后可清理
  - Spring Boot 采用 4.1.3（用户选项写的是 3.x；因 3.5.x OSS 支持已结束而改用 4.1.x，Java 17 基线不变），如需严格 3.x 需重新决策
  - 患者列表「地址」列在 1440 视口下偏窄（需横向滚动）；唯一索引改为函数索引后未做执行计划验证

## 定位与范围

医院场景的「ruoyi-vue-pro」：把医院、科室、患者等公共功能做成底座，新系统复制本仓库定制即可，不必重复开发。

本次交付**网络版**（达梦 DM8 + 服务器 + 浏览器多终端）。只维护达梦脚本；单机版（SQLite）、MySQL 脚本、患者导出、logo 白色版、多实例高可用均未纳入。

功能范围：登录认证与锁定、RBAC 权限、关键操作审计、医院管理、科室管理、患者管理（含脱敏）。

## 技术栈（锁定版本）

- 后端：Java 17（`maven.compiler.release=17`，本机 JDK 21 编译运行）、Spring Boot 4.1.3、Spring Security 7.1.3、Spring Session Data Redis 4.1.2、MyBatis-Plus 3.5.18（`mybatis-plus-spring-boot4-starter`）、达梦驱动 `com.dameng:DmJdbcDriver18` 8.1.3.140、Maven Wrapper 3.9.9
- 数据库：达梦 DM8 8.1.2.128（镜像 `xuxuclassmate/dameng:20251203`），`COMPATIBLE_MODE=0` 原生模式
- 缓存/会话：Redis 7.4-alpine
- 前端：vue-pure-admin 7.0.0（Vue 3 + TypeScript + Vite + Element Plus），pnpm（Node ≥ 22.22、pnpm ≥ 11）

## 目录

```
backend/   bis-dependencies(BOM) / bis-framework / bis-module-system / bis-module-hospital / bis-module-dept / bis-module-patient / bis-server
web/       vue-pure-admin 基座 + views/{login,welcome,hospital,dept,patient,system}
deploy/    docker-compose.yml（达梦+Redis，带卷）、.env.example、init-db.sh、sql/00_init_schema.sql、README.md
docs/      summary/（本目录）
```

## 关键决策

1. **后端基线**：Java 17 + Spring Boot 4.1.x（用户确认遵循医疗规范，不沿用 ruoyi-vue-pro 的 Java 8 + Spring Boot 2.7.18）。ruoyi-vue-pro 只借鉴模块分层与命名惯例，不复制代码。
2. **登录页**：全屏内联医疗语义 SVG 背景 + 居中卡片（用户确认）。背景颜色全用 `--el-color-*` 令牌，不用 `public/*.svg` 外部引用（外部 SVG 无法继承页面 CSS 变量）。
3. **Redis**：引入（用户确认），用于会话、登录失败锁定；已记录引入理由。
4. **多医院**：医院为顶层维度，科室/患者都带 `hospital_id`，服务端按用户授权医院隔离；超级管理员（`*:*:*`）不受限。
5. **达梦账号与模式**：模式 `BIS`，属主为迁移账号 `BIS_MIG`（可 DDL）；应用账号 `BIS_APP` 仅 `CREATE SESSION` + 逐表 DML；不以 SYSDBA 运行业务。达梦 `GRANT_SCHEMA=0` 且 SYSDBA 无法授予 `CREATE ANY TABLE`，因此业务模式必须由迁移账号拥有。
6. **受控迁移**：Flyway 无达梦原生支持，自研轻量迁移器（`BIS_SCHEMA_VERSION` 表、按版本号升序、SHA-256 校验和、已执行幂等、失败即停并保留现场、应用启动失败）。当前迁移到 V6。
7. **逻辑删除 + 唯一约束**：`(业务编码, DELETED)` 唯一索引会导致「新增→删除→再新增→再删除」冲突且达梦把唯一冲突翻译为 `DataIntegrityViolationException`（不是 `DuplicateKeyException`）。V6 改用函数索引，末列 `CASE WHEN DELETED = 0 THEN 0 ELSE ID END`，并加全局兜底把唯一冲突转成 409 + 中文 msg。
8. **患者脱敏**：列表中证件号、手机号、地址默认脱敏；详情需 `patient:detail`；保存接口响应也是脱敏的，**编辑必须先调详情接口取完整值回填**，否则会把掩码写回库。

## 验证结果（本机实测）

- 后端：`./mvnw test` 61 个测试通过（系统 23 / 医院 9 / 科室 11 / 患者 18）；启动自检（数据库、迁移状态、Redis）通过，`/api/health` UP
- 前端：`pnpm lint` / `pnpm typecheck` / `pnpm build` 均 0 error；`pnpm test:e2e`（Playwright 冒烟：真实登录 + 遍历全部菜单路由，无控制台 error、无 5xx）通过
- 认证：登录失败返回 HTTP 200 + `code 1000` + 具体原因（不能用 401，否则前端会直接跳登录页）；5 次失败锁定 15 分钟；停用账号拒绝登录；登出后会话失效
- 权限与隔离：无权限 403；只绑定单个医院的用户访问其它医院数据 403；患者详情无 `patient:detail` 403
- 审计：登录成功/失败、权限变更、患者查看/修改/删除均有记录，无口令令牌；审计无修改删除接口
- 达梦：11 张表、102 个字段均有 `COMMENT ON`；分页用 `DbType.DM`；迁移幂等与失败即停均实测

## 本地运行方式

```bash
# 1) 起达梦 + Redis（带卷）
cd deploy && cp .env.example .env   # 填口令；本机用 /home/xujian/bin/docker-compose
/home/xujian/bin/docker-compose up -d
./init-db.sh                        # 幂等建模式与账号

# 2) 起后端（口令无默认值，缺失即启动失败）
cd backend && ./mvnw -q clean package
cd .. && set -a && . deploy/.env && set +a
java -jar backend/bis-server/target/bis-server-1.0.0.jar

# 3) 起前端
cd web && pnpm install && pnpm dev   # 8848，/api 代理到 8080
```

## 给后续任务的注意事项

- 新增业务模块：后端建 `bis-module-xxx` + 新迁移脚本 `V<版本>__xxx.sql`（达梦原生语法 + `COMMENT ON`），**新权限码必须幂等写入 `SYS_PERMISSION`**，否则超管权限展开不含该码会 403；前端建 `views/xxx` + `router/modules/xxx.ts`（带 `meta.permission`），菜单图标要在 `src/components/ReIcon/src/offlineIcon.ts` 注册。
- 业务模块 pom 需要依赖 `bis-module-system` 才能用 `UserHospitalService` 与 `@BisAudit`。
- 迁移器会在迁移后把新表 DML 授予应用账号；不要用 SYSDBA 运行业务。
- 前端页面与组件不得写十六进制色值（品牌资产 `public/logo.svg`、`favicon` 与 `src/config/chart-colors.ts` 例外）。
- 口令只在 `deploy/.env`（被忽略），仓库只提交 `.env.example`；临时文件放 `.tmp/`。
- 破坏性操作（删容器、删数据、重建）必须先向用户确认。
