import { http, type EnableStatus } from "@/api/http";

/** 组织机构节点类型：医院 / 院区 / 科室 */
export type OrgNodeType = "ORG" | "CAMPUS" | "DEPT";

/**
 * 三级组织机构树节点。
 *
 * 医院节点带 Logo；院区节点带等级、性质、床位数；科室节点带类型与负责人。
 */
export interface OrgTreeNode {
  /** 雪花 ID */
  id: string;
  type: OrgNodeType;
  code: string;
  name: string;
  /** 医院 Logo（仅医院节点） */
  logoUrl?: string | null;
  status: EnableStatus;
  sortOrder?: number;
  /** 医院等级（院区节点） */
  level?: string;
  /** 医院性质（院区节点） */
  nature?: string;
  address?: string;
  phone?: string;
  /** 床位数（院区节点） */
  bedCount?: number;
  /** 科室类型（科室节点） */
  deptType?: string;
  /** 负责人（科室节点） */
  leader?: string;
  remark?: string;
  children?: Array<OrgTreeNode>;
}

/** 医院（顶层组织机构）新增 / 编辑表单 */
export interface OrgForm {
  id?: string;
  code: string;
  name: string;
  address?: string;
  phone?: string;
  sortOrder?: number;
  status: EnableStatus;
  logoUrl?: string;
  remark?: string;
}

/** 组织机构三级树（权限码 `hospital:list`） */
export const getOrgTree = () => http.get<Array<OrgTreeNode>>("/api/org/tree");

/** 新增医院（权限码 `hospital:save`，仅超级管理员） */
export const createOrg = (data: OrgForm) =>
  http.post<OrgTreeNode>("/api/org", data);

/** 编辑医院（权限码 `hospital:save`，仅超级管理员） */
export const updateOrg = (id: string, data: OrgForm) =>
  http.put<OrgTreeNode>(`/api/org/${id}`, data);

/** 启用 / 停用医院（权限码 `hospital:save`，仅超级管理员） */
export const updateOrgStatus = (id: string, status: EnableStatus) =>
  http.put<void>(`/api/org/${id}/status`, { status });

/** 逻辑删除医院：下属仍有院区时被拒绝（权限码 `hospital:delete`） */
export const deleteOrg = (id: string) => http.delete<void>(`/api/org/${id}`);

/** 上传医院 Logo（权限码 `hospital:save`，仅超级管理员） */
export const uploadOrgLogo = (id: string, file: File) => {
  const data = new FormData();
  data.append("file", file);
  return http.post<OrgTreeNode>(`/api/org/${id}/logo`, data, {
    headers: { "Content-Type": "multipart/form-data" }
  });
};

/** 树节点唯一键：机构类型 + ID，避免不同层级 ID 冲突 */
export const orgNodeKey = (type: OrgNodeType, id: string) => `${type}:${id}`;

/** 展平三级树为「类型:ID → 名称」映射，用于数据范围回显 */
export function flattenOrgNames(
  nodes: Array<OrgTreeNode>,
  map = new Map<string, string>()
) {
  nodes.forEach(node => {
    map.set(orgNodeKey(node.type, node.id), node.name);
    if (node.children?.length) flattenOrgNames(node.children, map);
  });
  return map;
}
