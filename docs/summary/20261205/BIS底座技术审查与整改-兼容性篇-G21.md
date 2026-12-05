# BIS 底座技术审查与整改 · 兼容性篇（G21）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G21 见 git log）
- 状态：已完成（G21 兼容性验证：JDK 17 与 Chromium 109）
- 未决事项：
  - 麒麟/UOS、ARM64、国产 JDK、国产浏览器本机无法实测，只提供 `docs/notes/信创验证清单.md`，不得声明已支持

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G21 兼容性验证

### 发现

- 一直用 JDK 21 编译运行，而 `maven.compiler.release=17`：语法上兼容，但「JDK 17 能不能跑起来」没有实测。
- 浏览器最低版本没有基线；Win7 内核上限是 Chromium 109，Tailwind v4 与 `color-mix()`、`oklch()` 是否可用没有验证。

### 修复

- 用 JDK 17（17.0.21.1）全量构建：`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./mvnw -q clean package` 通过。
- 用 JDK 17 启动 jar 并登录验证（`restart-backend.sh` 原先固定用 PATH 里的 java，已改为尊重 `JAVA_HOME`）。
- 在 `.tmp/legacy-browser/` 安装 Playwright 1.29（自带 Chromium 109.0.5414.46），对**生产构建**（`vite preview`）登录并逐个访问 10 个主要路由，截图留档。
- 检索构建产物中的外链（iconify、Google Fonts、jsDelivr、unpkg、cdnjs），全部为 0 处。
- README 增加浏览器最低版本与已/未验证清单；新增 `docs/notes/信创验证清单.md`（待实测项的判定方法）。

### 验证

- JDK 17 构建通过；JDK 17 启动后登录 `/api/system/auth/me` 返回 200。
- Chromium 109：10 个路由全部 PASS，`failedRoutes=0 consoleErrors=0 server5xx=0`；截图在 `.tmp/legacy-browser/shots/`（11 张，含登录页）。
- 构建产物外链检查：6 类外链域名均为 0。
- 不需要 PostCSS 降级：Chromium 109 下 Tailwind v4 的样式表现正常（页面标题、表格、弹窗截图均正常）。

### 顺带修正

- 字典接口的分页/参数传递多包了一层 `params`，导致 `?params[typeCode]=...`；改为直接传对象（此前工作区里已有未提交的修改，本次一并提交）。

### 给后续任务的注意事项

- 本地开发仍可用 JDK 21 编译（`release=17` 保证字节码兼容），但**交付验收必须用 JDK 17 跑一遍**：`JAVA_HOME=.../java-17-openjdk-amd64 ./mvnw -q clean package` 并用同一 JDK 启动。
- 浏览器基线写进对外文档前先跑 Chromium 109：`.tmp/legacy-browser/smoke-109.mjs`（指向 `vite preview`）。
- 外链检查是硬门禁：新增依赖后 `grep` 一遍 `dist`，出现 `iconify.design`、`fonts.googleapis` 之类的域名就是引入了在线资源。
