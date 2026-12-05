# BIS 底座技术审查与整改 · 品牌篇（G17）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G17 见 git log）
- 状态：已完成（G17 品牌配置点与 Logo 候选）
- 未决事项：
  - Logo 定稿需用户在 6 个候选中选择（G26），选中后替换 `public/logo.svg`、`favicon.ico` 并补 `logo-white.svg`

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G17 品牌配置点与 Logo 候选

### 发现

- 标题、名称、版权散落在 `index.html`、登录页、页脚与打包横幅里，复制成新系统时要满仓库搜。
- 只有一个模糊的小尺寸 logo，没有可选方案，也没有深色模式版本。

### 修复

- `platform-config.json` 增加四个品牌配置点：`SubTitle`、`LoginFooter`、`Copyright`、`Company`；登录页副标题与脚注、页脚（年份 + 版权方 + 版本）都改为读配置。
- `types/global.d.ts` 补对应类型，避免各处 `any`。
- `index.html` 语言改为 `zh-CN`；打包横幅从 pure-admin 欢迎语改为本产品信息。
- 生成 6 个 Logo 候选（64×64 视口、单色 `currentColor`，跟随主题色、放大不糊）：盾牌十字、心电心形、医院楼体、科室节点、病历卡片、字母 B 结构；对比页在 `.tmp/logo-candidates/index.html`（含深色预览）。

### 验证

- `pnpm lint`、`pnpm typecheck`、`pnpm build` 均 0 error。
- 候选页存在：`.tmp/logo-candidates/index.html` 与 6 个 SVG。

### 给后续任务的注意事项

- 复制成新系统时只改 `platform-config.json` 的四个品牌字段与 `AppKey`，不要再改页面里的标题字面量。
- 新增的 Logo 必须是 `currentColor` 的单色 SVG（深色模式与主题色都靠它），不要用带内联 hex 的多彩图片。
- 最终选定与 favicon 生成在 G26 与用户确认一起做。
