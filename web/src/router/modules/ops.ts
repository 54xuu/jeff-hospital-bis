import { ops } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/ops",
  name: "Ops",
  component: Layout,
  redirect: "/ops/online",
  meta: {
    icon: "ep/monitor",
    title: "运维监控",
    rank: ops
  },
  children: [
    {
      path: "/ops/online",
      name: "OpsOnline",
      component: () => import("@/views/ops/online/index.vue"),
      meta: {
        title: "在线用户",
        permission: "system:online:list"
      }
    },
    {
      path: "/ops/job",
      name: "OpsJob",
      component: () => import("@/views/ops/job/index.vue"),
      meta: {
        title: "定时任务",
        permission: "system:job:list"
      }
    },
    {
      path: "/ops/login-log",
      name: "OpsLoginLog",
      component: () => import("@/views/ops/login-log/index.vue"),
      meta: {
        title: "登录日志",
        permission: "system:audit:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
