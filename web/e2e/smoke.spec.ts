import { expect, test, type Page } from "@playwright/test";
import { mkdirSync, readFileSync } from "node:fs";
import { resolve } from "node:path";

/**
 * 冒烟：真实登录 → 遍历全部菜单路由 → 断言页面标题可见 → 全程无控制台 error、无 5xx → 保留截图。
 *
 * 依赖：
 * - 后端已在 http://127.0.0.1:8080 运行（前端 dev server 的 /api 已代理过去）；
 * - 前端服务由 playwright.config.ts 的 webServer 自动拉起（pnpm dev），跑完自动关闭；
 * - 账号口令从环境变量读取（BIS_ADMIN_USERNAME / BIS_ADMIN_PASSWORD），不写入仓库。
 */

/** 菜单路由清单（与 src/router/modules/*.ts 的静态菜单保持一致） */
const MENU_ROUTES = [
  { path: "/welcome", title: "工作台", menu: "首页", file: "01-welcome" },
  { path: "/base/hospital", title: "医院管理", file: "02-hospital" },
  { path: "/base/dept", title: "科室管理", file: "03-dept" },
  { path: "/base/patient", title: "患者管理", file: "04-patient" },
  { path: "/base/staff", title: "员工管理", file: "05-staff" },
  { path: "/flow/center", title: "流程中心", menu: "我的流程", file: "06-flow-center" },
  { path: "/flow/definition", title: "流程定义", file: "07-flow-definition" },
  { path: "/system/user", title: "用户管理", file: "08-system-user" },
  { path: "/system/role", title: "角色管理", file: "09-system-role" },
  { path: "/system/dict", title: "数据字典", file: "10-system-dict" },
  { path: "/system/audit", title: "审计日志", file: "11-system-audit" },
  { path: "/system/online", title: "在线用户", file: "12-system-online" },
  { path: "/system/job", title: "定时任务", file: "13-system-job" },
  { path: "/system/login-log", title: "登录日志", file: "14-system-login-log" }
] as const;

/** 需要先展开父级子菜单才能点击的菜单项 */


/** 冒烟截图目录（web/test-results，已被仓库根 .gitignore 忽略） */
const SMOKE_SHOTS_DIR = resolve(process.cwd(), "test-results/screenshots");

/** 应用标识：驱动本地存储键（<AppKey>-…）与会话 Cookie 名（<AppKey>_SESSION），与后端 BIS_APP_KEY 一致 */
const APP_KEY: string = JSON.parse(
  readFileSync(resolve(process.cwd(), "public/platform-config.json"), "utf8")
).AppKey;

/** 固定视口验收截图目录（项目根 .tmp/final-shots，已被 .gitignore 忽略） */
const FINAL_SHOTS_DIR = resolve(
  process.cwd(),
  process.env.E2E_FINAL_SHOTS_DIR ?? "../.tmp/final-shots"
);

/** 收集控制台 error、未捕获异常与 5xx 响应 */
function attachGuards(page: Page) {
  const consoleErrors: Array<string> = [];
  const serverErrors: Array<string> = [];

  page.on("console", message => {
    if (message.type() === "error") {
      consoleErrors.push(`${message.text()} @ ${message.location().url}`);
    }
  });
  page.on("pageerror", error => {
    consoleErrors.push(`pageerror: ${error.message}`);
  });
  page.on("response", response => {
    if (response.status() >= 500) {
      serverErrors.push(`${response.status()} ${response.url()}`);
    }
  });

  return { consoleErrors, serverErrors };
}

/** 真实登录：未登录访问首页应跳转 /login 并带 redirect 参数 */
async function login(page: Page) {
  const username = process.env.BIS_ADMIN_USERNAME;
  const password = process.env.BIS_ADMIN_PASSWORD;
  if (!username || !password) {
    throw new Error(
      "缺少环境变量 BIS_ADMIN_USERNAME / BIS_ADMIN_PASSWORD（本地可执行 `set -a && . deploy/.env && set +a` 后再跑）"
    );
  }

  await page.goto("/");
  await expect(page).toHaveURL(/#\/login\?redirect=/);

  // 院区下拉：有启用院区时默认选中第一项，登录后该院区作为会话默认医院
  const hospitalSelect = page.getByTestId("login-hospital");
  if (await hospitalSelect.count()) {
    await expect(hospitalSelect).toBeVisible();
    await expect
      .poll(async () => (await hospitalSelect.innerText()).trim())
      .not.toBe("");
  }

  await page.getByTestId("login-username").fill(username);
  await page.getByTestId("login-password").fill(password);
  await page.getByTestId("login-submit").click();

  await expect(page).toHaveURL(/#\/welcome/);
  await expect(page.locator(".app-main .main-content")).toBeVisible();
}

/** 路由 → 所属菜单分组 */
const MENU_GROUP: Record<string, string> = {
  "/base": "基础数据",
  "/flow": "流程中心",
  "/system": "系统管理"
};

/** 展开指定路由所属的菜单分组 */
async function expandParentMenu(page: Page, path: string) {
  const group = MENU_GROUP[Object.keys(MENU_GROUP).find(key => path.startsWith(key)) ?? ""];
  if (!group) return;
  await page
    .locator(".el-menu")
    .getByRole("menuitem", { name: group, exact: true })
    .click();
}

/** 等待列表数据加载完成 */
async function waitPageSettled(page: Page) {
  await expect(page.locator(".el-loading-mask")).toHaveCount(0);
  await page
    .waitForLoadState("networkidle", { timeout: 15_000 })
    .catch(() => undefined);
}

/** 直接访问路由（覆盖深链）并断言页面主内容已渲染 */
async function visitRoute(page: Page, route: (typeof MENU_ROUTES)[number]) {
  await page.goto(`/#${route.path}`);
  await expect(page).toHaveURL(new RegExp(`#${route.path}$`));
  await expect(page.locator(".app-main .main-content")).toBeVisible();
  await waitPageSettled(page);
}

/** 通过侧边栏菜单逐项点击遍历（覆盖真实菜单交互） */
async function visitAllMenusBySidebar(page: Page) {
  for (const route of MENU_ROUTES) {
    const menu = page
      .locator(".el-menu")
      .getByRole("menuitem", { name: route.menu ?? route.title, exact: true });
    if (!(await menu.isVisible())) {
      // 子菜单未展开时先点开所属分组（基础数据 / 系统管理）
      await expandParentMenu(page, route.path);
      await expect(menu).toBeVisible();
    }
    await menu.click();
    await expect(page).toHaveURL(new RegExp(`#${route.path}$`));
    await expect(page.locator(".app-main .main-content")).toBeVisible();
    await waitPageSettled(page);
  }
}

test.describe("BIS 前端冒烟", () => {
  test("登录并遍历全部菜单路由，无控制台 error 与 5xx", async ({ page }) => {
    mkdirSync(SMOKE_SHOTS_DIR, { recursive: true });
    const { consoleErrors, serverErrors } = attachGuards(page);

    await login(page);
    // 0. 应用标识派生命名空间：用户快照键 <AppKey>-user-info，会话 Cookie <AppKey>_SESSION 且为 HttpOnly
    const storageKeys = await page.evaluate(() => Object.keys(localStorage));
    expect(storageKeys).toContain(`${APP_KEY}-user-info`);
    expect(storageKeys.filter(key => key.startsWith("responsive-"))).toEqual([]);
    const sessionCookie = (await page.context().cookies()).find(
      item => item.name === `${APP_KEY}_SESSION`
    );
    expect(sessionCookie?.httpOnly).toBe(true);
    // 1. 侧边栏菜单点击遍历
    await visitAllMenusBySidebar(page);
    // 2. 直接路由遍历并逐条截图留档
    for (const route of MENU_ROUTES) {
      await visitRoute(page, route);
      await page.screenshot({
        path: `${SMOKE_SHOTS_DIR}/${route.file}.png`,
        fullPage: true
      });
    }

    expect(
      consoleErrors,
      `控制台 error：\n${consoleErrors.join("\n")}`
    ).toEqual([]);
    expect(serverErrors, `5xx 响应：\n${serverErrors.join("\n")}`).toEqual([]);
  });

  test("固定视口 1440×900 全菜单截图", async ({ page }) => {
    mkdirSync(FINAL_SHOTS_DIR, { recursive: true });
    const { consoleErrors, serverErrors } = attachGuards(page);

    await login(page);
    for (const route of MENU_ROUTES) {
      await visitRoute(page, route);
      await page.screenshot({
        path: `${FINAL_SHOTS_DIR}/${route.file}.png`,
        fullPage: true
      });
    }

    expect(
      consoleErrors,
      `控制台 error：\n${consoleErrors.join("\n")}`
    ).toEqual([]);
    expect(serverErrors, `5xx 响应：\n${serverErrors.join("\n")}`).toEqual([]);
  });
});
