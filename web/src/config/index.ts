import axios from "axios";
import type { App } from "vue";

let config: object = {};

/** 应用标识缺省值 */
const DEFAULT_APP_KEY = "bis";
/** 应用标识的合法格式，与后端环境变量 BIS_APP_KEY 的校验规则一致 */
const APP_KEY_PATTERN = /^[a-z][a-z0-9_-]{1,31}$/;

const setConfig = (cfg?: unknown) => {
  config = Object.assign(config, cfg);
  // 本地存储的命名空间统一由 AppKey 派生，避免两处配置不一致
  (config as PlatformConfigs).ResponsiveStorageNameSpace = `${appKey()}-`;
};

const getConfig = (key?: string): PlatformConfigs => {
  if (typeof key === "string") {
    const arr = key.split(".");
    if (arr && arr.length) {
      let data = config;
      arr.forEach(v => {
        if (data && typeof data[v] !== "undefined") {
          data = data[v];
        } else {
          data = null;
        }
      });
      return data as PlatformConfigs;
    }
  }
  return config as PlatformConfigs;
};

/**
 * 应用标识：来自 `platform-config.json` 的 `AppKey`，必须与后端环境变量 `BIS_APP_KEY` 一致。
 * 驱动本地用户快照的存储键与模板本地存储的命名空间；不合法时回退为 `bis` 并告警。
 */
const appKey = (): string => {
  const key = getConfig().AppKey ?? DEFAULT_APP_KEY;
  if (APP_KEY_PATTERN.test(key)) return key;
  console.warn(
    `platform-config.json 的 AppKey「${key}」不合法（只能使用小写字母开头的 2～32 位小写字母、数字、下划线或中划线），已回退为「${DEFAULT_APP_KEY}」`
  );
  return DEFAULT_APP_KEY;
};

/** 获取项目动态全局配置 */
export const getPlatformConfig = async (app: App): Promise<undefined> => {
  app.config.globalProperties.$config = getConfig();
  return axios({
    method: "get",
    url: `${import.meta.env.VITE_PUBLIC_PATH}platform-config.json`
  })
    .then(({ data: config }) => {
      let $config = app.config.globalProperties.$config;
      // 自动注入系统配置
      if (app && $config && typeof config === "object") {
        $config = Object.assign($config, config);
        app.config.globalProperties.$config = $config;
        // 设置全局配置
        setConfig($config);
      }
      return $config;
    })
    .catch(() => {
      throw "请在public文件夹下添加platform-config.json配置文件";
    });
};

/** 本地响应式存储的命名空间：`<AppKey>-` */
const responsiveStorageNameSpace = () => getConfig().ResponsiveStorageNameSpace;

export { getConfig, setConfig, appKey, responsiveStorageNameSpace };
