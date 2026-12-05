import { staff } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/staff",
  name: "Staff",
  component: Layout,
  redirect: "/staff/list",
  meta: {
    icon: "ep/user",
    title: "员工管理",
    rank: staff
  },
  children: [
    {
      path: "/staff/list",
      name: "StaffList",
      component: () => import("@/views/staff/index.vue"),
      meta: {
        title: "员工档案",
        permission: "staff:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
