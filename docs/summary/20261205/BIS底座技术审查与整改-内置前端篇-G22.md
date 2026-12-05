# BIS 底座技术审查与整改 · 内置前端篇（G22）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G22 见 git log）
- 状态：已完成（G22 后端 jar 内置前端静态资源）
- 未决事项：
  - 内置前端时 `VITE_PUBLIC_PATH` 必须是 `/`；若部署在子路径（如 `/bis/`），要么改 `VITE_PUBLIC_PATH` 与 `server.servlet.context-path` 保持一致，要么继续用 Nginx 前置

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G22 jar 内置前端

### 发现

- 最小部署要同时起后端与 Nginx（或 Vite），多一个组件就多一处配置与故障点；客户单机服务器往往只愿意装一个服务。

### 修复

- `bis-server` 增加 Maven profile `web`：`process-resources` 阶段把 `web/dist` 复制到 `target/classes/static`，随 jar 一起打包。
- 安全放行静态资源：`/`、`/index.html`、`/favicon.ico`、`/logo.svg`、`/logo-white.svg`、`/platform-config.json`、`/assets/**`、`/static/**`（登录页必须匿名可取）。
- README 写明打包命令、`VITE_PUBLIC_PATH` 与 `server.servlet.context-path` 的对齐规则。

### 验证

- `cd web && pnpm build` → `cd backend && ./mvnw -q -Pweb clean package`：jar 内 `BOOT-INF/classes/static/` 有 72 个文件，含 `index.html` 与 `platform-config.json`。
- 启动该 jar：`GET /`、`/index.html`、`/platform-config.json` 均 200，返回的是前端页面。
- `E2E_BASE_URL=http://127.0.0.1:8080 pnpm test:e2e`（不启动 Vite）：4 个用例全部通过——登录、15 个菜单路由、模块增删改、检验报告流转都在内置前端上跑通。

### 给后续任务的注意事项

- 交付打包统一用 `-Pweb`；不加该 profile 打出来的 jar 没有前端，只提供 `/api`。
- 静态资源路径与 `VITE_PUBLIC_PATH` 必须一致：默认 `/`。改子路径时两处一起改，并确认后端 `server.servlet.context-path`。
- 静态资源已加入匿名放行清单；新增根目录资源（如额外的 svg）时记得同步 `permit-paths`。
