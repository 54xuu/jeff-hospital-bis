import { baseData } from "@/router/enums";
const Layout = () => import("@/layout/index.vue");

export default {
  path: "/base",
  name: "BaseData",
  component: Layout,
  redirect: "/base/hospital",
  meta: {
    icon: "ep/coin",
    title: "基础数据",
    rank: baseData
  },
  children: [
    {
      path: "/base/hospital",
      name: "HospitalIndex",
      component: () => import("@/views/hospital/index.vue"),
      meta: {
        title: "医院管理",
        permission: "hospital:list"
      }
    },
    {
      path: "/base/dept",
      name: "DeptIndex",
      component: () => import("@/views/dept/index.vue"),
      meta: {
        title: "科室管理",
        permission: "dept:list"
      }
    },
    {
      path: "/base/patient",
      name: "PatientIndex",
      component: () => import("@/views/patient/index.vue"),
      meta: {
        title: "患者管理",
        permission: "patient:list"
      }
    },
    {
      path: "/base/staff",
      name: "StaffList",
      component: () => import("@/views/staff/index.vue"),
      meta: {
        title: "员工管理",
        permission: "staff:list"
      }
    }
  ]
} satisfies RouteConfigsTable;
