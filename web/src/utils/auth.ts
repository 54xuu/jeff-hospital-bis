import { storageLocal, isString, isIncludeAllChildren } from "@pureadmin/utils";
import { appKey } from "@/config";

/** 用户被授权的医院（雪花 ID，JSON 中为字符串） */
export interface HospitalBrief {
  id: string;
  code: string;
  name: string;
  /** 状态：1 启用 / 0 停用 */
  status?: number;
}

/**
 * 本地用户快照
 * 会话由服务端 Cookie（HttpOnly）维持，本地只存快照用于渲染菜单与按钮权限，不存任何 token
 */
export interface UserSnapshot {
  userId: string;
  username: string;
  displayName: string;
  roleCodes: Array<string>;
  permissions: Array<string>;
  hospitals: Array<HospitalBrief>;
  defaultHospitalId: string;
  /** 默认院区名称：优先取员工档案科室所在院区，否则取授权院区第一条 */
  defaultHospitalName?: string;
  /** 默认院区所属医院名称，用于展示「医院 · 院区」 */
  orgName?: string;
  /** 当前用户所属科室名称；未关联员工档案或未分配科室时为空 */
  deptName?: string;
  /** 是否必须先修改密码（管理员重置或密码过期） */
  mustChangePassword?: boolean;
}

/**
 * 本地用户快照的存储键：`<AppKey>-user-info`。
 * AppKey 取自 `platform-config.json`，复制底座生成新系统时随 AppKey 一起切换，
 * 与后端的会话 Cookie 名（`<AppKey>_SESSION`）同源。
 */
export const getUserKey = () => `${appKey()}-user-info`;

/** 超级管理员权限码 */
export const allPerms = "*:*:*";

/** 读取本地用户快照 */
export function getUserSnapshot(): UserSnapshot | null {
  return storageLocal().getItem<UserSnapshot>(getUserKey()) ?? null;
}

/** 写入本地用户快照 */
export function setUserSnapshot(snapshot: UserSnapshot) {
  storageLocal().setItem(getUserKey(), snapshot);
}

/** 清空本地用户快照 */
export function removeUserSnapshot() {
  storageLocal().removeItem(getUserKey());
}

/** 是否有按钮级别的权限（根据登录接口返回的 `permissions` 字段进行判断） */
export const hasPerms = (value: string | Array<string>): boolean => {
  if (!value) return false;
  const permissions = getUserSnapshot()?.permissions ?? [];
  if (permissions.length === 1 && permissions[0] === allPerms) return true;
  const isAuths = isString(value)
    ? permissions.includes(value)
    : isIncludeAllChildren(value, permissions);
  return isAuths ? true : false;
};

/**
 * 是否超级管理员（持有全权限码 `*:*:*`）。
 * 只用于隐藏注定会被服务端拒绝的入口，服务端校验才是安全边界。
 */
export const isSuperAdmin = (): boolean =>
  (getUserSnapshot()?.permissions ?? []).includes(allPerms);
