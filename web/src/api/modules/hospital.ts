import {
  http,
  type EnableStatus,
  type PageParams,
  type PageResult
} from "@/api/http";

/** 医院（院区） */
export interface HospitalItem {
  /** 雪花 ID */
  id: string;
  /** 所属医院（顶层组织机构）ID */
  orgId?: string;
  /** 医院编码（唯一） */
  code: string;
  name: string;
  /** 等级 */
  level?: string;
  /** 性质 */
  nature?: string;
  address?: string;
  /** 联系电话 */
  phone?: string;
  /** 床位数 */
  bedCount?: number;
  /** 排序号 */
  sortOrder?: number;
  status: EnableStatus;
  /** 医院 Logo：外部地址或站内路径 */
  logoUrl?: string;
  remark?: string;
  createTime?: string;
}

/** 登录页匿名院区选项：启用医院的 ID、名称与 Logo */
export interface HospitalPublicItem {
  id: string;
  name: string;
  logoUrl?: string | null;
}

/** 医院分页查询条件 */
export interface HospitalQuery extends PageParams {
  keyword?: string;
  status?: EnableStatus;
}

/** 医院新增 / 编辑表单 */
export type HospitalForm = Omit<HospitalItem, "id" | "createTime"> & {
  id?: string;
};

/** 医院分页列表（权限码 `hospital:list`） */
export const getHospitalPage = (params: HospitalQuery) =>
  http.get<PageResult<HospitalItem>>("/api/hospital/page", params);

/** 医院下拉列表：只返回当前用户可见的启用医院（权限码 `hospital:list`） */
export const getHospitalList = () =>
  http.get<Array<HospitalItem>>("/api/hospital/list");

/** 新增医院（权限码 `hospital:save`，仅超级管理员可执行） */
export const createHospital = (data: HospitalForm) =>
  http.post<HospitalItem>("/api/hospital", data);

/** 编辑医院（权限码 `hospital:save`） */
export const updateHospital = (id: string, data: HospitalForm) =>
  http.put<HospitalItem>(`/api/hospital/${id}`, data);

/** 逻辑删除医院（权限码 `hospital:delete`） */
export const deleteHospital = (id: string) =>
  http.delete<void>(`/api/hospital/${id}`);

/** 启用 / 停用医院（权限码 `hospital:save`） */
export const updateHospitalStatus = (id: string, status: EnableStatus) =>
  http.put<void>(`/api/hospital/${id}/status`, { status });

/** 上传医院 Logo（权限码 `hospital:save`，仅超管） */
export const uploadHospitalLogo = (id: string, file: File) => {
  const data = new FormData();
  data.append("file", file);
  return http.post<HospitalItem>(`/api/hospital/${id}/logo`, data, {
    headers: { "Content-Type": "multipart/form-data" }
  });
};

/** 登录页匿名院区列表：全部启用医院（无需登录） */
export const getPublicHospitals = () =>
  http.get<Array<HospitalPublicItem>>("/api/public/hospitals");

/** 登录页匿名品牌：启用医院的名称与 Logo（同一医院下各院区共用） */
export interface HospitalBranding {
  orgName?: string | null;
  logoUrl?: string | null;
}

/** 登录页匿名品牌信息（无需登录） */
export const getPublicBranding = () =>
  http.get<HospitalBranding>("/api/public/branding");
