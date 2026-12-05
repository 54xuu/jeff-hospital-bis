import { hospital } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/hospital",
  name: "Hospital",
  component: Layout,
  redirect: "/hospital/index",
  meta: {
    icon: "ep/office-building",
    title: "医院管理",
    rank: hospital
  },
  children: [
    {
      path: "/hospital/index",
      name: "HospitalIndex",
      component: () => import("@/views/hospital/index.vue"),
      meta: {
        title: "医院管理",
        permission: "hospital:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
