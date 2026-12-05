# Checklist

## 仓库与文档
- [x] `README.md` 覆盖定位、功能范围、技术栈与锁定版本、目录结构、快速开始、复制新系统指南、信创已验证与未验证范围、质量门禁、已知限制
- [x] `AGENTS.md` 引用全局规则 `~/.codex/AGENTS.md`，并记录采用《医疗软件开发规范》与《前端样式规范（vue-pure-admin）》、交付网络版、技术栈版本、信创验证范围
- [x] `.gitignore` 忽略 `node_modules`、`target`、`.tmp/`、`.env`、IDE 目录
- [x] `docs/summary/20261205/<任务中文名>.md` 与 `docs/summary/INDEX.md` 已按记忆协议编写
- [x] 仓库内无真实口令、令牌与个人隐私

## 后端骨架
- [x] Maven 多模块结构符合 spec（`bis-dependencies`、`bis-framework`、`bis-module-system`、`bis-module-hospital`、`bis-module-dept`、`bis-module-patient`、`bis-server`）
- [x] 编译目标为 Java 17，Spring Boot 4.1.x 稳定版且版本锁定，无 SNAPSHOT
- [x] 单进程启动成功，未引入注册中心 / 配置中心 / 网关 / MQ / ES / K8s
- [x] 提供 `application.yaml` 与 `application-network.yaml`
- [x] 业务代码中无数据库类型判断

## 认证、权限与审计
- [x] 会话存 Redis 且使用 Cookie，前端未把 token 写入 localStorage
- [x] 密码为 BCrypt 哈希，无明文、无硬编码口令、无隐藏万能账号
- [x] 初始化管理员采用安全设置方式，仓库无默认弱口令
- [x] 登录失败锁定次数与时长可配置，锁定生效
- [x] 登录失败返回并展示具体原因，不是统一的「用户名或密码错误」
- [x] 登出后服务端会话失效
- [x] 无权限访问受保护接口返回 403 且不返回业务数据
- [x] 审计覆盖登录成功与失败、权限变更、患者数据查看 / 修改 / 删除，含操作者、时间、动作、对象、结果
- [x] 普通用户无法修改或删除审计记录
- [x] 日志不输出密码、令牌与不必要的患者敏感信息

## 公共业务模块
- [x] 医院管理：字段齐全，支持分页、条件查询、新增、编辑、启用 / 停用、逻辑删除，医院编码唯一
- [x] 科室、患者及业务表携带 `hospital_id`，服务端按用户授权医院过滤，越权读取被拒
- [x] 科室管理：树形列表、CRUD、启用 / 停用、逻辑删除，院内编码唯一，上级科室不可成环
- [x] 患者管理：分页、条件查询、新增、编辑、详情、逻辑删除，院内患者编号与证件号唯一
- [x] 患者列表中证件号、手机号、地址默认脱敏，查看完整值需权限
- [x] 患者数据查看、修改、删除均写入审计

## 达梦与信创
- [x] 使用 `com.dameng:DmJdbcDriver18` 且版本锁定
- [x] DDL 为达梦原生语法（`COMPATIBLE_MODE=0` 下可执行），表与字段均有 `COMMENT ON` 注释
- [x] 分页使用 DM 方言；主键、布尔、时间、金额类型映射有明确约定
- [x] 迁移器按序执行、已执行版本幂等、失败即停并保留现场与错误日志
- [x] 未使用 ORM 运行时自动建表或改表
- [x] 应用运行账号与迁移账号权限分离，未以 SYSDBA 运行业务
- [x] 文档如实区分已验证与未验证的信创组合，未把「可运行」表述为已获信创认证

## Docker 部署
- [x] `deploy/docker-compose.yml` 锁定达梦 tag，含 Redis，数据卷持久化，端口仅绑 `127.0.0.1`
- [x] 仓库只提交 `.env.example`，真实口令不入库
- [x] 文档记录 hub 页面抓取的部署方式、默认账号口令注意事项与 `ENABLE_BLOB_CMP_FLAG` 说明
- [x] 现有达梦容器缺数据卷的问题已校验并记录，重建方案未擅自执行（已按用户明确授权先备份再重建为带卷容器）
- [x] 重复执行部署不覆盖已有业务数据

## 前端基座
- [x] 基于 vue-pure-admin 7.0.0 完整模板，pnpm 使用并提交 `pnpm-lock.yaml`
- [x] mock 服务与演示数据已移除
- [x] 页面与组件无十六进制色值（品牌资产与图表色配置除外）
- [x] 菜单静态定义在 `src/router/modules/*.ts` 并带 `meta: { title, permission }`
- [x] 菜单图标已在 `offlineIcon.ts` 注册，侧边栏折叠后图标可见
- [x] 默认 hash 路由；路由守卫覆盖未登录跳转、已登录回首页、权限不足 403
- [x] 页面骨架符合 `.page` padding 20px、`.main-content` 外边距 0、列表页与弹窗表单统一约定
- [x] 交付离线可用，无 CDN、外链字体、远程图片与远程脚本

## 登录页与品牌
- [x] 背景为全屏内联医疗语义 SVG，颜色全部使用 `--el-color-*` 令牌
- [x] 主题色与暗色模式切换后背景与卡片配色自适应
- [x] 居中卡片包含品牌行（BIS logo + 系统名称 + 副标题）、用户名、密码、错误提示区、登录按钮、底部说明行
- [x] 系统名称与浏览器标题取自 `platform-config.json` 的 `Title`，favicon 已同步替换
- [x] `web/public/logo.svg` 为 BIS 字母结合医疗元素，配色与 `EpThemeColor` 一致
- [x] 未预填演示账号，无手机登录 / 二维码 / 注册 / 忘记密码入口

## 质量门禁与交付
- [x] `pnpm lint`、`pnpm typecheck`、`pnpm build` 均 0 error
- [x] `pnpm test:e2e` 冒烟覆盖登录与全部菜单路由，无控制台错误、无 5xx，截图产物保留
- [x] `mvn test` 通过，后端启动自检（数据库、迁移状态、Redis）通过
- [ ] 固定视口截图已由人工确认观感
- [ ] 改动已提交并推送至 `origin/main`
