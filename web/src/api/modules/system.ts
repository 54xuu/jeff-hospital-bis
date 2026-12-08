import {
  http,
  type EnableStatus,
  type PageParams,
  type PageResult
} from "@/api/http";

/** 系统用户 */
export interface SystemUserItem {
  /** 关联的员工档案 ID */
  staffId?: string;
  /** 雪花 ID */
  id: string;
  username: string;
  displayName: string;
  phone?: string;
  /** 角色编码 */
  roleCodes?: Array<string>;
  /** 授权医院 ID */
  hospitalIds?: Array<string>;
  status: EnableStatus;
  remark?: string;
  createTime?: string;
}

/** 系统用户分页查询条件 */
export interface SystemUserQuery extends PageParams {
  keyword?: string;
  status?: EnableStatus;
  /** 只返回已绑定该医院的用户 */
  hospitalId?: string;
}

/** 系统用户新增 / 编辑表单（编辑时 `password` 非空则重置密码） */
export type SystemUserForm = Omit<SystemUserItem, "id" | "createTime"> & {
  id?: string;
  password?: string;
  /** 关联的员工档案 ID（可选，用于从员工带出显示名） */
  staffId?: string;
};

/** 角色 */
export interface SystemRoleItem {
  /** 雪花 ID */
  id: string;
  code: string;
  name: string;
  /** 权限码集合 */
  permissions?: Array<string>;
  status: EnableStatus;
  remark?: string;
  createTime?: string;
}

/** 角色新增 / 编辑表单（角色编码创建后不可修改） */
export type SystemRoleForm = Omit<SystemRoleItem, "id" | "createTime"> & {
  id?: string;
};

/** 权限码目录项（角色配置界面使用） */
export interface SystemPermissionItem {
  id: string;
  /** 权限码 */
  code: string;
  /** 权限名称 */
  name: string;
  /** 所属模块 */
  module?: string;
  sortOrder?: number;
  remark?: string;
}

/** 当前用户可授予的角色 */
export interface GrantableRole {
  /** 雪花 ID */
  id: string;
  code: string;
  name: string;
}

/** 当前用户可授予的权限码 */
export interface GrantablePermission {
  code: string;
  name: string;
  /** 所属模块 */
  module?: string;
}

/**
 * 当前用户的授权上限（登录即可访问）。
 * 非超级管理员只会收到不超过自身权限的部分，不含内置超级管理员角色与 `*:*:*`。
 */
export interface Grantable {
  superAdmin: boolean;
  roles: Array<GrantableRole>;
  permissions: Array<GrantablePermission>;
}

/** 审计日志（只读，后端不提供修改与删除） */
export interface AuditLogItem {
  /** 雪花 ID */
  id: string;
  /** 操作者用户名 */
  operator?: string;
  /** 动作标识 */
  action?: string;
  /** 对象类型 */
  targetType?: string;
  /** 对象标识 */
  targetId?: string;
  /** 对象摘要（`对象类型:对象标识`） */
  target?: string;
  /** 结果：SUCCESS / FAILURE */
  result?: string;
  /** 失败时的异常类型 */
  errorType?: string;
  /** 补充说明 */
  detail?: string;
  /** 客户端 IP */
  clientIp?: string;
  /** 客户端标识 */
  userAgent?: string;
  /** 操作发生时的默认医院 */
  hospitalId?: string;
  /** 处理耗时（毫秒） */
  durationMs?: number;
  /** 发生时间 */
  createTime?: string;
}

/** 修改自己的密码（任何已登录用户可用） */
export const changePassword = (data: {
  currentPassword: string;
  newPassword: string;
}) => http.post<void>("/api/system/auth/password", data);

/** 个人资料 */
export interface ProfileInfo {
  userId: string;
  username: string;
  displayName: string;
  phone?: string;
  roleCodes: string[];
  lastLoginAt?: string;
  passwordUpdatedAt?: string;
  mustChangePassword: boolean;
}

/** 查看个人资料 */
export const getProfile = () => http.get<ProfileInfo>("/api/system/profile");

/** 修改个人资料（只能改显示名与联系电话） */
export const updateProfile = (data: { displayName: string; phone?: string }) =>
  http.put<ProfileInfo>("/api/system/profile", data);

/** 审计日志分页查询条件 */
export interface AuditLogQuery extends PageParams {
  keyword?: string;
  /** 动作标识（精确匹配） */
  action?: string;
  /** 结果：SUCCESS / FAILURE */
  result?: string;
  /** 开始时间：`yyyy-MM-dd` 或 `yyyy-MM-dd HH:mm:ss` */
  startTime?: string;
  /** 结束时间：格式同 `startTime` */
  endTime?: string;
}

/** 用户分页列表（权限码 `system:user:list`） */
export const getUserPage = (params: SystemUserQuery) =>
  http.get<PageResult<SystemUserItem>>("/api/system/user/page", params);

/** 新增用户（权限码 `system:user:save`，密码必填且不少于 8 位） */
export const createUser = (data: SystemUserForm) =>
  http.post<SystemUserItem>("/api/system/user", data);

/** 编辑用户（权限码 `system:user:save`） */
export const updateUser = (id: string, data: SystemUserForm) =>
  http.put<SystemUserItem>(`/api/system/user/${id}`, data);

/** 删除用户（权限码 `system:user:delete`） */
export const deleteUser = (id: string) =>
  http.delete<void>(`/api/system/user/${id}`);

/** 启用 / 停用用户（权限码 `system:user:save`） */
export const updateUserStatus = (id: string, status: EnableStatus) =>
  http.put<void>(`/api/system/user/${id}/status`, { status });

/** 重置用户密码（权限码 `system:user:save`，密码不少于 8 位） */
export const resetUserPassword = (id: string, password: string) =>
  http.put<void>(`/api/system/user/${id}/password`, { password });

/** 角色列表（权限码 `system:role:list`） */
export const getRoleList = () =>
  http.get<Array<SystemRoleItem>>("/api/system/role/list");

/** 当前用户可授予的角色与权限码（登录即可访问，服务端已按授权上限过滤） */
export const getGrantable = () =>
  http.get<Grantable>("/api/system/role/grantable");

/** 权限码目录（权限码 `system:role:list`） */
export const getPermissionList = () =>
  http.get<Array<SystemPermissionItem>>("/api/system/permission/list");

/** 新增角色（权限码 `system:role:save`） */
export const createRole = (data: SystemRoleForm) =>
  http.post<SystemRoleItem>("/api/system/role", data);

/** 编辑角色（权限码 `system:role:save`，编码不可修改） */
export const updateRole = (id: string, data: SystemRoleForm) =>
  http.put<SystemRoleItem>(`/api/system/role/${id}`, data);

/** 删除角色（权限码 `system:role:delete`） */
export const deleteRole = (id: string) =>
  http.delete<void>(`/api/system/role/${id}`);

/** 角色绑定的机构类型：ORG 医院 / CAMPUS 院区 / DEPT 科室 */
export type RoleOrgType = "ORG" | "CAMPUS" | "DEPT";

/** 角色绑定的单个机构 */
export interface RoleOrgItem {
  orgType: RoleOrgType;
  /** 机构 ID（雪花 ID） */
  orgId: string;
}

/** 审计日志分页列表（权限码 `system:audit:list`） */
export const getAuditPage = (params: AuditLogQuery) =>
  http.get<PageResult<AuditLogItem>>("/api/system/audit/page", params);

/** 角色绑定的数据范围（权限码 `system:role:list`） */
export const getRoleOrgs = (id: string) =>
  http.get<Array<RoleOrgItem>>(`/api/system/role/${id}/orgs`);

/** 保存角色数据范围：全量替换（权限码 `system:role:org`） */
export const saveRoleOrgs = (id: string, orgs: Array<RoleOrgItem>) =>
  http.put<Array<RoleOrgItem>>(`/api/system/role/${id}/orgs`, { orgs });
