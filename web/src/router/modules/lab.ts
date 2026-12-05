import { lab } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/lab",
  name: "Lab",
  component: Layout,
  redirect: "/lab/report",
  meta: {
    icon: "ep/first-aid-kit",
    title: "检验示例",
    rank: lab
  },
  children: [
    {
      path: "/lab/report",
      name: "LabReport",
      component: () => import("@/views/lab/report/index.vue"),
      meta: {
        title: "检验报告",
        permission: "lab:report:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
