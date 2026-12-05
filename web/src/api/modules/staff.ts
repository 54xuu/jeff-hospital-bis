import {
  http,
  type EnableStatus,
  type PageParams,
  type PageResult
} from "@/api/http";

/** 员工档案 */
export interface StaffItem {
  id: string;
  hospitalId: string;
  staffNo: string;
  name: string;
  pinyinCode?: string;
  gender?: string;
  deptId?: string;
  title?: string;
  position?: string;
  jobCategory?: string;
  qualification?: string;
  phone?: string;
  status: EnableStatus;
  remark?: string;
  createTime?: string;
}

export interface StaffQuery extends PageParams {
  hospitalId?: string;
  deptId?: string;
  keyword?: string;
  status?: EnableStatus;
}

export type StaffForm = Omit<StaffItem, "id" | "createTime" | "pinyinCode"> & {
  id?: string;
};

/** 员工分页（权限码 staff:list） */
export const getStaffPage = (params: StaffQuery) =>
  http.get<PageResult<StaffItem>>("/api/staff/page", params);

/** 员工下拉（用于用户管理选员工带出显示名） */
export const getStaffOptions = (hospitalId: string) =>
  http.get<Array<StaffItem>>("/api/staff/options", { hospitalId });

export const createStaff = (data: StaffForm) =>
  http.post<StaffItem>("/api/staff", data);

export const updateStaff = (id: string, data: StaffForm) =>
  http.put<StaffItem>(`/api/staff/${id}`, data);

export const updateStaffStatus = (id: string, status: EnableStatus) =>
  http.put<void>(`/api/staff/${id}/status`, { status });

export const deleteStaff = (id: string) =>
  http.delete<void>(`/api/staff/${id}`);
