import { http, type PageParams, type PageResult } from "@/api/http";

/** 在线用户会话 */
export interface OnlineUserItem {
  sessionId: string;
  userId?: string;
  username: string;
  displayName?: string;
  loginTime?: string;
}

export const getOnlineUsers = () =>
  http.get<Array<OnlineUserItem>>("/api/system/online/list");

export const kickOnlineUser = (sessionId: string) =>
  http.delete<void>(`/api/system/online/${sessionId}`);

/** 定时任务 */
export interface JobItem {
  id: string;
  code: string;
  name: string;
  handler: string;
  cron?: string;
  status: number;
  remark?: string;
  lastRunAt?: string;
}

export interface JobLogItem {
  id: string;
  jobCode: string;
  jobName?: string;
  triggerType: string;
  startTime?: string;
  endTime?: string;
  durationMs?: number;
  result: string;
  message?: string;
}

export const getJobList = () =>
  http.get<Array<JobItem>>("/api/system/job/list");

export const updateJobStatus = (id: string, status: number) =>
  http.put<void>(`/api/system/job/${id}/status`, { status });

export const runJob = (code: string) =>
  http.post<JobLogItem>(`/api/system/job/${code}/run`);

export const getJobLogs = (params: PageParams & { jobCode?: string }) =>
  http.get<PageResult<JobLogItem>>("/api/system/job/log/page", params);

/** 审计导出：直接打开下载地址，会话 Cookie 自动携带 */
export const auditExportUrl = (params: Record<string, string | undefined>) => {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value) search.set(key, value);
  });
  return `/api/system/audit/export?${search.toString()}`;
};
