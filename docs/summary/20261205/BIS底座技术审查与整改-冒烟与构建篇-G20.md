# BIS 底座技术审查与整改 · 冒烟与构建篇（G20）

- 日期：2026-12-06
- 关联提交或计划：`.jeff/plans/整改BIS底座安全缺陷并补齐基础能力.md`（G20 见 git log）
- 状态：已完成（G20 冒烟扩展与生产构建）
- 未决事项：
  - 冒烟以接口级为主（快、稳），页面级仍由 smoke 用例覆盖；个别页面级交互（如权限树勾选）没有单独用例

本篇是 [`BIS底座技术审查与整改.md`](BIS底座技术审查与整改.md) 的分篇。

## G20 冒烟扩展与生产构建

### 发现

- 冒烟只有「登录 + 遍历菜单」，接口与页面 5xx 之外的业务回归没有覆盖（新增/修改/删除都可能悄悄坏掉）。
- 只在 dev 模式跑过，生产构建（压缩、按需加载、base 路径）没有验证。

### 修复

- 新增 `e2e/modules.spec.ts`：一次跑通医院 → 科室 → 患者 → 员工 → 字典（类型+数据）的增、改、查、删，数据带随机后缀、结束时逆序清理。
- 已有 `e2e/lab-flow.spec.ts` 覆盖检验报告完整流转（提交 → 审核通过）。
- 账号默认取 `deploy/.env` 的 `BIS_ADMIN_USERNAME` / `BIS_ADMIN_PASSWORD`（`pnpm test:e2e` 脚本已 source），也支持 `E2E_USERNAME` / `E2E_PASSWORD` 覆盖；密码缺失时跳过需要登录的用例。
- `playwright.config.ts` 支持 `E2E_SERVER=preview`：用 `pnpm preview --port 8848 --strictPort` 起生产构建，其余逻辑不变。

### 验证

- dev 模式：`pnpm test:e2e` 4 个用例全部通过。
- 生产构建模式：`pnpm build && E2E_SERVER=preview pnpm test:e2e` 4 个用例全部通过（生产包 3.22 MB，含全部页面与离线资源）。

### 给后续任务的注意事项

- 新增模块时在 `e2e/modules.spec.ts` 里补一段增改删，保持「每个业务模块至少一条冒烟」。
- 需要登录的用例统一用 `E2E_USERNAME`/`E2E_PASSWORD`（默认读 `deploy/.env`），不要在用例里写死账号或口令。
- 交付验收两种模式都要跑：dev（快速反馈）与 preview（生产构建）。
