import { http } from "@/api/http";
import type { UserSnapshot } from "@/utils/auth";

/** 登录入参 */
export interface LoginParams {
  username: string;
  password: string;
  /** 登录页选择的院区 ID；不传时沿用默认医院 */
  hospitalId?: string;
}

/** 登录（失败时后端返回 `code !== 0`，`msg` 为具体原因） */
export const login = (data: LoginParams) =>
  http.post<UserSnapshot>("/api/system/auth/login", data);

/** 当前登录用户（刷新页面后恢复登录态） */
export const getCurrentUser = () =>
  http.get<UserSnapshot>("/api/system/auth/me");

/** 登出（使服务端会话失效） */
export const logout = () => http.post<void>("/api/system/auth/logout");
