import { http, type EnableStatus } from "@/api/http";

/** 科室类型：临床 / 医技 / 行政 / 其他 */
export type DeptType = "clinical" | "medical" | "admin" | "other";

/** 科室 */
export interface DeptItem {
  /** 雪花 ID */
  id: string;
  /** 所属医院 */
  hospitalId: string;
  /** 科室编码（院内唯一） */
  code: string;
  name: string;
  type?: DeptType;
  /** 上级科室（空表示顶级科室） */
  parentId?: string;
  /** 负责人 */
  leader?: string;
  /** 排序号 */
  sortOrder?: number;
  status: EnableStatus;
  remark?: string;
  createTime?: string;
  /** 树形查询时返回 */
  children?: Array<DeptItem>;
}

/** 科室树查询条件 */
export interface DeptQuery {
  hospitalId?: string;
  keyword?: string;
  status?: EnableStatus;
}

/** 科室新增 / 编辑表单 */
export type DeptForm = Omit<DeptItem, "id" | "children" | "createTime"> & {
  id?: string;
};

/** 科室树形列表（权限码 `dept:list`） */
export const getDeptTree = (params: DeptQuery) =>
  http.get<Array<DeptItem>>("/api/dept/tree", params);

/** 新增科室（权限码 `dept:save`） */
export const createDept = (data: DeptForm) =>
  http.post<DeptItem>("/api/dept", data);

/** 编辑科室（权限码 `dept:save`，所属医院创建后不可修改） */
export const updateDept = (id: string, data: DeptForm) =>
  http.put<DeptItem>(`/api/dept/${id}`, data);

/** 逻辑删除科室（权限码 `dept:delete`） */
export const deleteDept = (id: string) => http.delete<void>(`/api/dept/${id}`);

/** 启用 / 停用科室（权限码 `dept:save`） */
export const updateDeptStatus = (id: string, status: EnableStatus) =>
  http.put<void>(`/api/dept/${id}/status`, { status });
