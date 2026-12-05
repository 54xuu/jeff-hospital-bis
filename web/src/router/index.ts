import { getConfig } from "@/config";
import NProgress from "@/utils/progress";
import { transformI18n } from "@/plugins/i18n";
import { buildHierarchyTree } from "@/utils/tree";
import remainingRouter from "./modules/remaining";
import { useMultiTagsStoreHook } from "@/store/modules/multiTags";
import { usePermissionStoreHook } from "@/store/modules/permission";
import { useUserStoreHook } from "@/store/modules/user";
import { isUrl, openLink, cloneDeep } from "@pureadmin/utils";
import {
  ascending,
  getTopMenu,
  getHistoryMode,
  findRouteByPath,
  handleAliveRoute,
  formatTwoStageRoutes,
  formatFlatteningRoutes
} from "./utils";
import {
  type Router,
  type RouteRecordRaw,
  type RouteComponent,
  createRouter
} from "vue-router";
import { getUserSnapshot, hasPerms, removeUserSnapshot } from "@/utils/auth";

/** 自动导入全部静态路由，无需再手动引入！匹配 src/router/modules 目录（任何嵌套级别）中具有 .ts 扩展名的所有文件，除了 remaining.ts 文件
 * 如何匹配所有文件请看：https://github.com/mrmlnc/fast-glob#basic-syntax
 * 如何排除文件请看：https://cn.vitejs.dev/guide/features.html#negative-patterns
 */
const modules: Record<string, any> = import.meta.glob(
  ["./modules/**/*.ts", "!./modules/**/remaining.ts"],
  {
    eager: true
  }
);

/** 原始静态路由（未做任何处理） */
const routes = [];

Object.keys(modules).forEach(key => {
  routes.push(modules[key].default);
});

/** 导出处理后的静态路由（三级及以上的路由全部拍成二级） */
export const constantRoutes: Array<RouteRecordRaw> = formatTwoStageRoutes(
  formatFlatteningRoutes(buildHierarchyTree(ascending(routes.flat(Infinity))))
);

/** 初始的静态路由，用于退出登录时重置路由 */
const initConstantRoutes: Array<RouteRecordRaw> = cloneDeep(constantRoutes);

/** 用于渲染菜单，保持原始层级 */
export const constantMenus: Array<RouteComponent> = ascending(
  routes.flat(Infinity)
).concat(...remainingRouter);

/** 不参与菜单的路由 */
export const remainingPaths = Object.keys(remainingRouter).map(v => {
  return remainingRouter[v].path;
});

/** 创建路由实例 */
export const router: Router = createRouter({
  history: getHistoryMode(import.meta.env.VITE_ROUTER_HISTORY),
  routes: constantRoutes.concat(...(remainingRouter as any)),
  strict: true,
  scrollBehavior(to, from, savedPosition) {
    return new Promise(resolve => {
      if (savedPosition) {
        return savedPosition;
      } else {
        if (from.meta.saveSrollTop) {
          const top: number =
            document.documentElement.scrollTop || document.body.scrollTop;
          resolve({ left: 0, top });
        }
      }
    });
  }
});

/** 记录已经加载的页面路径 */
const loadedPaths = new Set<string>();

/** 重置已加载页面记录 */
export function resetLoadedPaths() {
  loadedPaths.clear();
}

/** 重置路由 */
export function resetRouter() {
  router.clearRoutes();
  for (const route of initConstantRoutes.concat(...(remainingRouter as any))) {
    router.addRoute(route);
  }
  router.options.routes = formatTwoStageRoutes(
    formatFlatteningRoutes(buildHierarchyTree(ascending(routes.flat(Infinity))))
  );
  usePermissionStoreHook().clearAllCachePage();
  resetLoadedPaths();
  sessionChecked = false;
}

/** 路由白名单 */
const whiteList = ["/login"];

const { VITE_HIDE_HOME } = import.meta.env;

/** 本次会话是否已通过 `/api/system/auth/me` 校验过登录态 */
let sessionChecked = false;

/** 加载登录态：校验服务端会话并刷新本地快照 */
async function loadSession() {
  try {
    await useUserStoreHook().loadUserInfo();
    sessionChecked = true;
  } catch (error) {
    // 会话失效（401）才清快照；网络异常时保留本地快照，避免误踢登录
    if ((error as { status?: number })?.status === 401) {
      removeUserSnapshot();
      sessionChecked = false;
      return false;
    }
    sessionChecked = true;
  }
  return true;
}

/** 首次进入时初始化菜单（按权限码过滤） */
function initMenus(to: ToRouteType) {
  if (usePermissionStoreHook().wholeMenus.length !== 0) return;
  usePermissionStoreHook().handleWholeMenus([]);
  if (useMultiTagsStoreHook().getMultiTagsCache) return;
  const route = findRouteByPath(to.path, router.options.routes[0].children);
  getTopMenu(true);
  if (route && route.meta?.title) {
    const { path, name, meta } = route;
    useMultiTagsStoreHook().handleTags("push", { path, name, meta });
  }
}

router.beforeEach(async (to: ToRouteType, _from) => {
  to.meta.loaded = loadedPaths.has(to.path);

  if (!to.meta.loaded) {
    NProgress.start();
  }

  if (to.meta?.keepAlive) {
    handleAliveRoute(to, "add");
    // 页面整体刷新和点击标签页刷新
    if (_from.name === undefined || _from.name === "Redirect") {
      handleAliveRoute(to);
    }
  }

  const externalLink = isUrl(to?.name as string);
  if (!externalLink) {
    to.matched.some(item => {
      if (!item.meta.title) return "";
      const Title = getConfig().Title;
      if (Title)
        document.title = `${transformI18n(item.meta.title)} | ${Title}`;
      else document.title = transformI18n(item.meta.title);
    });
  }

  // 1. 加载登录态：本地没有快照即视为未登录
  if (!getUserSnapshot()) {
    sessionChecked = false;
    if (whiteList.includes(to.path)) return true;
    return { path: "/login", query: { redirect: to.fullPath } };
  }

  // 2. 已登录访问登录页 → 回首页
  if (to.path === "/login") return { path: "/" };

  // 3. 首次进入（或刷新）用 `/me` 校验服务端会话
  if (!sessionChecked && !(await loadSession())) {
    return { path: "/login", query: { redirect: to.fullPath } };
  }

  // 4. 权限码不足 → 403
  if (to.meta?.permission && !hasPerms(to.meta.permission)) {
    return { path: "/error/403" };
  }

  // 开启隐藏首页后在浏览器地址栏手动输入首页welcome路由则跳转到404页面
  if (VITE_HIDE_HOME === "true" && to.fullPath === "/welcome") {
    return { path: "/error/404" };
  }

  // 5. 首次进入初始化菜单
  initMenus(to);

  // name为超链接
  if (externalLink) {
    openLink(to?.name as string);
    NProgress.done();
    return false;
  }
});

router.afterEach(to => {
  loadedPaths.add(to.path);
  NProgress.done();
});

export default router;
