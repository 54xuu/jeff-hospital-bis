import {
  http,
  type EnableStatus,
  type PageParams,
  type PageResult
} from "@/api/http";

/** 患者 */
export interface PatientItem {
  /** 雪花 ID */
  id: string;
  /** 所属医院 */
  hospitalId: string;
  /** 患者编号（院内唯一） */
  patientNo: string;
  name: string;
  /** 性别：male 男 / female 女 / unknown 未知 */
  gender?: string;
  birthday?: string;
  /** 证件类型 */
  idType?: string;
  /** 证件号（院内唯一，列表中脱敏） */
  idNo?: string;
  /** 手机号（列表中脱敏） */
  phone?: string;
  /** 地址（列表中脱敏） */
  address?: string;
  /** 医保号 */
  insuranceNo?: string;
  /** 姓名拼音码（后端生成） */
  pinyinCode?: string;
  /** 年龄（后端按出生日期计算） */
  age?: number;
  /** 民族（字典 ethnicity） */
  ethnicity?: string;
  /** 婚姻状况（字典 marital_status） */
  maritalStatus?: string;
  /** 职业（字典 occupation） */
  occupation?: string;
  /** 工作单位 */
  workUnit?: string;
  /** 血型（字典 blood_type） */
  bloodType?: string;
  /** 联系人姓名 */
  contactName?: string;
  /** 联系人电话 */
  contactPhone?: string;
  /** 与患者关系 */
  contactRelation?: string;
  status: EnableStatus;
  remark?: string;
  createTime?: string;
}

/** 患者分页查询条件（姓名 / 编号 / 证件号 / 手机号） */
export interface PatientQuery extends PageParams {
  hospitalId?: string;
  keyword?: string;
  status?: EnableStatus;
}

/** 患者新增 / 编辑表单 */
export type PatientForm = Omit<PatientItem, "id" | "createTime"> & {
  id?: string;
};

/** 患者分页列表（权限码 `patient:list`，敏感字段脱敏） */
export const getPatientPage = (params: PatientQuery) =>
  http.get<PageResult<PatientItem>>("/api/patient/page", params);

/** 患者详情（权限码 `patient:detail`，返回完整敏感字段） */
export const getPatientDetail = (id: string) =>
  http.get<PatientItem>(`/api/patient/${id}`);

/** 新增患者（权限码 `patient:save`） */
export const createPatient = (data: PatientForm) =>
  http.post<PatientItem>("/api/patient", data);

/** 编辑患者（权限码 `patient:save`，所属医院创建后不可修改） */
export const updatePatient = (id: string, data: PatientForm) =>
  http.put<PatientItem>(`/api/patient/${id}`, data);

/** 逻辑删除患者（权限码 `patient:delete`） */
export const deletePatient = (id: string) =>
  http.delete<void>(`/api/patient/${id}`);
