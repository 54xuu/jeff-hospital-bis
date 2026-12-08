import type { RouteRecordName } from "vue-router";
import type { HospitalBrief } from "@/utils/auth";

export type cacheType = {
  mode: string;
  name?: RouteRecordName;
};

export type positionType = {
  startIndex?: number;
  length?: number;
};

export type appType = {
  sidebar: {
    opened: boolean;
    withoutAnimation: boolean;
    // 判断是否手动点击Collapse
    isClickCollapse: boolean;
  };
  layout: string;
  device: string;
  viewportSize: { width: number; height: number };
  sortSwap: boolean;
};

export type multiType = {
  path: string;
  name: string;
  meta: any;
  query?: object;
  params?: object;
};

export type setType = {
  title: string;
  fixedHeader: boolean;
  hiddenSideBar: boolean;
};

export type userType = {
  userId: string;
  username: string;
  displayName: string;
  roleCodes: Array<string>;
  permissions: Array<string>;
  hospitals: Array<HospitalBrief>;
  defaultHospitalId: string;
  /** 默认院区名称：优先取员工档案科室所在院区 */
  defaultHospitalName?: string;
  /** 默认院区所属医院名称，用于展示「医院 · 院区」 */
  orgName?: string;
  /** 当前用户所属科室名称 */
  deptName?: string;
};
