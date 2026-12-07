import { system } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/system",
  name: "System",
  component: Layout,
  redirect: "/system/user",
  meta: {
    icon: "ep/setting",
    title: "系统管理",
    rank: system
  },
  children: [
    {
      path: "/system/user",
      name: "SystemUser",
      component: () => import("@/views/system/user/index.vue"),
      meta: {
        icon: "ep/user",
        title: "用户管理",
        permission: "system:user:list"
      }
    },
    {
      path: "/system/role",
      name: "SystemRole",
      component: () => import("@/views/system/role/index.vue"),
      meta: {
        icon: "ri/shield-user-line",
        title: "角色管理",
        permission: "system:role:list"
      }
    },
    {
      path: "/system/profile",
      name: "SystemProfile",
      component: () => import("@/views/system/profile/index.vue"),
      meta: {
        icon: "ri/user-settings-line",
        title: "个人中心",
        // 从右上角用户菜单进入，不在左侧菜单显示
        showLink: false
      }
    },
    {
      path: "/system/dict",
      name: "SystemDict",
      component: () => import("@/views/system/dict/index.vue"),
      meta: {
        icon: "ri/book-2-line",
        title: "数据字典",
        permission: "system:dict:list"
      }
    },
    {
      path: "/system/online",
      name: "OpsOnline",
      component: () => import("@/views/ops/online/index.vue"),
      meta: {
        icon: "ri/team-line",
        title: "在线用户",
        permission: "system:online:list"
      }
    },
    {
      path: "/system/job",
      name: "OpsJob",
      component: () => import("@/views/ops/job/index.vue"),
      meta: {
        icon: "ri/timer-line",
        title: "定时任务",
        permission: "system:job:list"
      }
    },
    {
      path: "/system/login-log",
      name: "OpsLoginLog",
      component: () => import("@/views/ops/login-log/index.vue"),
      meta: {
        icon: "ri/login-circle-line",
        title: "登录日志",
        permission: "system:audit:list"
      }
    },
    {
      path: "/system/audit",
      name: "SystemAudit",
      component: () => import("@/views/system/audit/index.vue"),
      meta: {
        icon: "ri/file-search-line",
        title: "审计日志",
        permission: "system:audit:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
