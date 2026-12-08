import { defineStore } from "pinia";
import {
  type userType,
  store,
  router,
  resetRouter,
  routerArrays
} from "../utils";
import {
  type LoginParams,
  login,
  getCurrentUser,
  logout
} from "@/api/modules/auth";
import { useMultiTagsStoreHook } from "./multiTags";
import {
  type UserSnapshot,
  getUserSnapshot,
  setUserSnapshot,
  removeUserSnapshot
} from "@/utils/auth";

/** 空快照 */
const emptySnapshot = (): userType => ({
  userId: "",
  username: "",
  displayName: "",
  roleCodes: [],
  permissions: [],
  hospitals: [],
  defaultHospitalId: "",
  defaultHospitalName: "",
  orgName: "",
  deptName: ""
});

export const useUserStore = defineStore("pure-user", {
  state: (): userType => {
    const snapshot = getUserSnapshot();
    return snapshot ? { ...emptySnapshot(), ...snapshot } : emptySnapshot();
  },
  actions: {
    /** 写入用户快照（内存 + 本地） */
    SET_SNAPSHOT(snapshot: UserSnapshot) {
      Object.assign(this, emptySnapshot(), snapshot);
      setUserSnapshot(snapshot);
    },
    /** 清空用户快照（内存 + 本地） */
    CLEAR_SNAPSHOT() {
      Object.assign(this, emptySnapshot());
      removeUserSnapshot();
    },
    /** 登录：成功后保存用户快照，会话由 Cookie 维持 */
    async loginByUsername(data: LoginParams) {
      const snapshot = await login(data);
      this.SET_SNAPSHOT(snapshot);
      return snapshot;
    },
    /** 拉取当前登录用户（刷新页面后恢复登录态） */
    async loadUserInfo() {
      const snapshot = await getCurrentUser();
      this.SET_SNAPSHOT(snapshot);
      return snapshot;
    },
    /** 登出：先让服务端会话失效，再清空本地快照 */
    async logOut() {
      try {
        await logout();
      } finally {
        this.CLEAR_SNAPSHOT();
        useMultiTagsStoreHook().handleTags("equal", [...routerArrays]);
        await router.push("/login");
        resetRouter();
      }
    }
  }
});

export function useUserStoreHook() {
  return useUserStore(store);
}
