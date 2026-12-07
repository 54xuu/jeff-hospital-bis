import { flow } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/flow",
  name: "Flow",
  component: Layout,
  redirect: "/flow/center",
  meta: {
    icon: "ep/connection",
    title: "流程中心",
    rank: flow
  },
  children: [
    {
      path: "/flow/center",
      name: "FlowCenter",
      component: () => import("@/views/flow/center/index.vue"),
      meta: {
        icon: "ri/task-line",
        title: "我的流程",
        permission: "flow:todo:list"
      }
    },
    {
      path: "/flow/definition",
      name: "FlowDefinition",
      component: () => import("@/views/flow/definition/index.vue"),
      meta: {
        icon: "ri/flow-chart",
        title: "流程定义",
        permission: "flow:definition:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
