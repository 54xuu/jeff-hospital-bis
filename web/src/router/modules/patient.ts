import { patient } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/patient",
  name: "Patient",
  component: Layout,
  redirect: "/patient/index",
  meta: {
    icon: "ep/user",
    title: "患者管理",
    rank: patient
  },
  children: [
    {
      path: "/patient/index",
      name: "PatientIndex",
      component: () => import("@/views/patient/index.vue"),
      meta: {
        title: "患者管理",
        permission: "patient:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
