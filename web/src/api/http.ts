import Axios, {
  type AxiosInstance,
  type AxiosRequestConfig,
  type CustomParamsSerializer
} from "axios";
import { stringify } from "qs";
import { message } from "@/utils/message";
import { removeUserSnapshot } from "@/utils/auth";

/** 后端统一响应信封 */
export interface ApiEnvelope<T = unknown> {
  code: number;
  data: T;
  msg: string;
}

/** 分页入参（`pageNo` 从 1 开始） */
export interface PageParams {
  pageNo: number;
  pageSize: number;
}

/** 分页返回 */
export interface PageResult<T> {
  list: Array<T>;
  total: number;
}

/** 状态：1 启用 / 0 停用 */
export type EnableStatus = 0 | 1;

/** 请求异常，携带业务码与 HTTP 状态码 */
export class ApiError extends Error {
  /** 业务码（信封 `code`） */
  code?: number;
  /** HTTP 状态码 */
  status?: number;

  constructor(msg: string, options?: { code?: number; status?: number }) {
    super(msg);
    this.name = "ApiError";
    this.code = options?.code;
    this.status = options?.status;
  }
}

/**
 * axios 实例
 * - Cookie 会话：开启 `withCredentials`，不注入 Authorization 头
 * - 信封解包：`code === 0` 返回 `data`，否则抛出 `msg`
 */
const instance: AxiosInstance = Axios.create({
  timeout: 15000,
  withCredentials: true,
  headers: {
    Accept: "application/json, text/plain, */*",
    "Content-Type": "application/json"
  },
  // 数组格式参数序列化（https://github.com/axios/axios/issues/5142）
  paramsSerializer: {
    serialize: stringify as unknown as CustomParamsSerializer
  }
});

/** 清空本地快照并跳转登录页（带 redirect） */
async function redirectToLogin() {
  removeUserSnapshot();
  const { router } = await import("@/router");
  const current = router.currentRoute.value;
  if (current.path === "/login") return;
  await router.replace({
    path: "/login",
    query: { redirect: current.fullPath }
  });
}

instance.interceptors.response.use(
  // 拦截器直接返回解包后的 data，因此返回类型显式放宽为 any
  (response): any => {
    const body = response.data as ApiEnvelope;
    if (body && typeof body === "object" && "code" in body) {
      if (body.code === 0) return body.data;
      return Promise.reject(
        new ApiError(body.msg || "请求失败", { code: body.code })
      );
    }
    return body;
  },
  (error): any => {
    if (Axios.isCancel(error)) {
      return Promise.reject(new ApiError("请求已取消"));
    }
    const status: number | undefined = error?.response?.status;
    const backendMsg: string | undefined = error?.response?.data?.msg;
    if (status === 401) {
      // 会话失效：清空快照并跳登录；登录接口自身返回 401 时保留后端原因
      void redirectToLogin();
      return Promise.reject(
        new ApiError(backendMsg || "登录状态已失效，请重新登录", { status })
      );
    }
    if (status === 403) {
      message("无权限访问该资源", { type: "warning" });
      return Promise.reject(
        new ApiError(backendMsg || "无权限访问该资源", { status })
      );
    }
    if (!error?.response) {
      return Promise.reject(
        new ApiError(error?.message || "网络异常，无法连接服务器")
      );
    }
    return Promise.reject(
      new ApiError(backendMsg || `请求失败（HTTP ${status}）`, { status })
    );
  }
);

/** 统一请求入口，返回值为解包后的 `data` */
export const http = {
  get<T>(url: string, params?: Recordable, config?: AxiosRequestConfig) {
    return instance.get<unknown, T>(url, { params, ...config });
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig) {
    return instance.post<unknown, T>(url, data, config);
  },
  put<T>(url: string, data?: unknown, config?: AxiosRequestConfig) {
    return instance.put<unknown, T>(url, data, config);
  },
  delete<T>(url: string, params?: Recordable, config?: AxiosRequestConfig) {
    return instance.delete<unknown, T>(url, { params, ...config });
  }
};
