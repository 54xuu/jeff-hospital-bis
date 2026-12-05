import { defineConfig } from "@playwright/test";

/** 前端开发服务端口（与 web/.env 的 VITE_PORT 保持一致） */
const PORT = Number(process.env.E2E_PORT ?? 8848);
const baseURL = process.env.E2E_BASE_URL ?? `http://127.0.0.1:${PORT}`;

export default defineConfig({
  testDir: "./e2e",
  // 截图等产物目录，已被仓库根 .gitignore 忽略
  outputDir: "test-results",
  timeout: 120_000,
  expect: { timeout: 15_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [["list"]],
  use: {
    baseURL,
    // 固定视口，供人工审阅截图
    viewport: { width: 1440, height: 900 },
    actionTimeout: 15_000,
    navigationTimeout: 30_000,
    screenshot: "only-on-failure"
    // 不开启 trace：避免把登录口令录进 trace 产物
  },
  projects: [{ name: "chromium", use: { browserName: "chromium" } }],
  // 冒烟自行拉起前端开发服务（/api 已代理到 127.0.0.1:8080），跑完自动关闭；
  // 已有服务在跑时直接复用（reuseExistingServer）
  webServer: {
    // E2E_SERVER=preview 时用生产构建预览（先 pnpm build）
    command:
      process.env.E2E_SERVER === "preview"
        ? `pnpm preview --port ${PORT} --strictPort`
        : "pnpm dev",
    url: baseURL,
    reuseExistingServer: true,
    timeout: 180_000,
    stdout: "ignore",
    stderr: "pipe"
  }
});
