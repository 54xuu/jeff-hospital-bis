import { dept } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/dept",
  name: "Dept",
  component: Layout,
  redirect: "/dept/index",
  meta: {
    icon: "ri/organization-chart",
    title: "科室管理",
    rank: dept
  },
  children: [
    {
      path: "/dept/index",
      name: "DeptIndex",
      component: () => import("@/views/dept/index.vue"),
      meta: {
        title: "科室管理",
        permission: "dept:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
