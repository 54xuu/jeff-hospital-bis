<script setup lang="ts">
import { computed, onBeforeMount, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useGlobal } from "@pureadmin/utils";
import type { FormInstance, FormRules } from "element-plus";
import { getConfig } from "@/config";
import { useDataThemeChange } from "@/layout/hooks/useDataThemeChange";
import { useUserStoreHook } from "@/store/modules/user";
import BisBrandLogo from "@/components/BisBrandLogo/index.vue";
import {
  getPublicBranding,
  type HospitalBranding
} from "@/api/modules/hospital";

import UserIcon from "~icons/ep/user";
import LockIcon from "~icons/ep/lock";
import SunLine from "~icons/ri/sun-line";
import MoonLine from "~icons/ri/moon-line";

defineOptions({
  name: "Login"
});

const router = useRouter();
const route = useRoute();
const { $storage } = useGlobal<GlobalPropertiesApi>();
const { dataTheme, dataThemeChange } = useDataThemeChange();

/** 系统名称：来自 platform-config.json，业务系统可自行替换 */
const systemTitle = getConfig("Title") || "医院基础信息系统";
const description = getConfig("LoginDescription");
const features: Array<string> =
  (getConfig("LoginFeatures") as unknown as Array<string>) ?? [];
const copyright = getConfig("Copyright") || systemTitle;
const author = getConfig("Author") || "";
const copyrightYear = new Date().getFullYear();
const hasFeatures = computed(() => features.some(item => !!item?.trim()));

const formRef = ref<FormInstance>();
const form = reactive({
  username: "",
  password: ""
});
const rules: FormRules = {
  username: [{ required: true, message: "请输入账号", trigger: "blur" }],
  password: [{ required: true, message: "请输入密码", trigger: "blur" }]
};
const loading = ref(false);
const errorMsg = ref("");

/** 登录前的匿名品牌：医院 Logo 由后台医院管理维护，各院区共用 */
const branding = ref<HospitalBranding | null>(null);
const logoFailed = ref(false);
const showHospitalLogo = computed(
  () => !!branding.value?.logoUrl && !logoFailed.value
);

const isDark = computed(() => !!dataTheme.value);

// 登录页不在布局层内，需自行按本地配置同步主题色与暗色模式，保证背景与卡片配色一致
onBeforeMount(() => {
  dataThemeChange($storage.layout?.themeMode);
});

onMounted(async () => {
  try {
    branding.value = await getPublicBranding();
  } catch {
    // 品牌接口不可用时回退内置 Logo，不阻塞登录
    branding.value = null;
  }
});

/** 切换浅色 / 深色主题，背景与卡片跟随 Element Plus 令牌自动适配 */
function toggleTheme() {
  dataTheme.value = !dataTheme.value;
  const mode = dataTheme.value ? "dark" : "light";
  $storage.layout = {
    ...$storage.layout,
    darkMode: dataTheme.value,
    themeMode: mode
  };
  dataThemeChange(mode);
}

/** 只接受站内相对路径，避免登录后被重定向到外部站点 */
function resolveRedirect() {
  const raw = String(route.query.redirect ?? "");
  return raw.startsWith("/") && !raw.startsWith("//") ? raw : "/";
}

async function onSubmit() {
  if (!formRef.value) return;
  const valid = await formRef.value.validate().catch(() => false);
  if (!valid) return;
  loading.value = true;
  errorMsg.value = "";
  try {
    const snapshot = await useUserStoreHook().loginByUsername({
      username: form.username.trim(),
      password: form.password
    });
    // 管理员重置或密码过期：先到个人中心改密，再回到原目标页
    if (snapshot?.mustChangePassword) {
      await router.replace({
        path: "/system/profile",
        query: { forcePassword: "1", redirect: resolveRedirect() }
      });
      return;
    }
    await router.replace(resolveRedirect());
  } catch (error) {
    // 展示服务端返回的具体原因（如「账号锁定 15 分钟」）或网络错误
    errorMsg.value = (error as Error)?.message || "登录失败，请稍后重试";
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="login-page">
    <!-- 全屏抽象医疗背景：分子结构、数据流、同心波纹、医疗十字阵列与心电波形，全部使用主题令牌 -->
    <svg
      class="login-bg"
      viewBox="0 0 1600 900"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id="login-base" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stop-color="var(--el-color-primary-light-9)" />
          <stop offset="55%" stop-color="var(--el-bg-color-page)" />
          <stop offset="100%" stop-color="var(--el-color-primary-light-9)" />
        </linearGradient>
        <radialGradient id="login-glow-a" cx="16%" cy="20%" r="50%">
          <stop
            offset="0%"
            stop-color="var(--el-color-primary-light-7)"
            stop-opacity="0.55"
          />
          <stop
            offset="100%"
            stop-color="var(--el-color-primary-light-9)"
            stop-opacity="0"
          />
        </radialGradient>
        <radialGradient id="login-glow-b" cx="88%" cy="80%" r="44%">
          <stop
            offset="0%"
            stop-color="var(--el-color-success-light-8)"
            stop-opacity="0.55"
          />
          <stop
            offset="100%"
            stop-color="var(--el-color-success-light-9)"
            stop-opacity="0"
          />
        </radialGradient>
        <pattern
          id="login-grid"
          width="56"
          height="56"
          patternUnits="userSpaceOnUse"
        >
          <path d="M56 0H0V56" class="bg-grid-line" />
        </pattern>
        <pattern
          id="login-dots"
          width="28"
          height="28"
          patternUnits="userSpaceOnUse"
        >
          <circle cx="2" cy="2" r="1.2" class="bg-dot" />
        </pattern>
        <pattern
          id="login-crosses"
          width="72"
          height="72"
          patternUnits="userSpaceOnUse"
        >
          <path d="M36 26v20M26 36h20" class="bg-cross-mark" />
        </pattern>
      </defs>

      <rect width="1600" height="900" fill="url(#login-base)" />
      <rect width="1600" height="900" fill="url(#login-glow-a)" />
      <rect width="1600" height="900" fill="url(#login-glow-b)" />
      <rect width="1600" height="900" fill="url(#login-grid)" class="bg-grid" />

      <!-- 柔和光带 -->
      <path
        class="bg-wave"
        d="M0 640C320 560 620 720 960 620S1400 520 1600 580V900H0Z"
      />

      <!-- 同心波纹：左右两处，模拟监护仪信号扩散 -->
      <g class="bg-ripple">
        <circle cx="150" cy="742" r="46" />
        <circle cx="150" cy="742" r="88" />
        <circle cx="150" cy="742" r="132" />
        <circle cx="1468" cy="176" r="40" />
        <circle cx="1468" cy="176" r="82" />
        <circle cx="1468" cy="176" r="126" />
      </g>

      <!-- 抽象圆环 -->
      <g class="bg-ring">
        <circle cx="300" cy="240" r="150" />
        <circle cx="300" cy="240" r="210" />
        <circle cx="1320" cy="220" r="120" />
        <circle cx="1320" cy="220" r="180" />
      </g>

      <!-- 分子结构：节点 + 连键，左右各一组 -->
      <g class="bg-molecule">
        <path d="M96 392l58-34 58 34v68l-58 34-58-34Z" />
        <path d="M212 392h64M212 460h64" />
        <circle cx="96" cy="392" r="6" />
        <circle cx="154" cy="358" r="6" />
        <circle cx="212" cy="392" r="6" />
        <circle cx="212" cy="460" r="6" />
        <circle cx="154" cy="494" r="6" />
        <circle cx="96" cy="460" r="6" />
        <circle cx="276" cy="392" r="6" />
        <circle cx="276" cy="460" r="6" />
      </g>
      <g class="bg-molecule bg-molecule--right">
        <path d="M1310 626l54-32 54 32v62l-54 32-54-32Z" />
        <path d="M1418 626h58" />
        <circle cx="1310" cy="626" r="6" />
        <circle cx="1364" cy="594" r="6" />
        <circle cx="1418" cy="626" r="6" />
        <circle cx="1418" cy="688" r="6" />
        <circle cx="1364" cy="720" r="6" />
        <circle cx="1310" cy="688" r="6" />
        <circle cx="1476" cy="626" r="6" />
      </g>

      <!-- 数据流：折线与节点，串联机构层级 -->
      <g class="bg-flow">
        <path d="M28 274h150l46-38h150l38 42h132" />
        <circle cx="28" cy="274" r="5" />
        <circle cx="178" cy="274" r="5" />
        <circle cx="224" cy="236" r="5" />
        <circle cx="374" cy="236" r="5" />
        <circle cx="412" cy="278" r="5" />
        <circle cx="544" cy="278" r="5" />
      </g>
      <g class="bg-flow bg-flow--right">
        <path d="M1600 468h-124l-40 40h-146l-34-34h-118" />
        <circle cx="1600" cy="468" r="5" />
        <circle cx="1476" cy="468" r="5" />
        <circle cx="1436" cy="508" r="5" />
        <circle cx="1290" cy="508" r="5" />
        <circle cx="1256" cy="474" r="5" />
        <circle cx="1138" cy="474" r="5" />
      </g>

      <!-- 医疗十字阵列：填补左右上角与右下空白 -->
      <rect
        x="1024"
        y="42"
        width="288"
        height="216"
        fill="url(#login-crosses)"
        class="bg-crosses"
      />
      <rect
        x="40"
        y="588"
        width="360"
        height="216"
        fill="url(#login-crosses)"
        class="bg-crosses"
      />
      <rect
        x="1120"
        y="716"
        width="336"
        height="144"
        fill="url(#login-dots)"
        class="bg-dots"
      />

      <!-- 心电波形 -->
      <path
        class="bg-ecg"
        d="M0 690H360l24-14 18 46 26-92 24 108 20-62 16 14H760l22-12 16 40 24-80 22 94 18-56 14 14H1600"
      />

      <!-- 医疗十字焦点 -->
      <g class="bg-cross">
        <path d="M1180 150v36M1162 168h36" />
        <path d="M420 150v28M406 164h28" />
        <path d="M760 700v30M745 715h30" />
      </g>
    </svg>

    <!-- 右上角主题切换 -->
    <div class="login-theme">
      <button
        type="button"
        class="login-theme__btn"
        :title="isDark ? '切换到浅色模式' : '切换到深色模式'"
        @click="toggleTheme"
      >
        <IconifyIconOffline :icon="isDark ? MoonLine : SunLine" />
      </button>
    </div>

    <!-- 主体：左侧品牌介绍 + 右侧登录卡片 -->
    <div class="login-body">
      <section class="login-intro">
        <div class="login-logo">
          <img
            v-if="showHospitalLogo"
            :src="branding?.logoUrl ?? ''"
            alt="医院 Logo"
            @error="logoFailed = true"
          />
          <BisBrandLogo v-else class="login-logo__fallback" />
        </div>
        <h1 class="login-title">{{ systemTitle }}</h1>
        <p v-if="description" class="login-desc">{{ description }}</p>
        <ul v-if="hasFeatures" class="login-features">
          <li
            v-for="item in features.filter(text => !!text?.trim())"
            :key="item"
          >
            {{ item }}
          </li>
        </ul>
      </section>

      <div class="login-panel-wrap">
        <div class="login-panel">
          <div class="login-panel-head">
            <div class="login-panel-title">{{ systemTitle }}</div>
          </div>

          <el-form
            ref="formRef"
            :model="form"
            :rules="rules"
            label-position="top"
            size="large"
            @keyup.enter="onSubmit"
            @submit.prevent="onSubmit"
          >
            <el-form-item label="账号" prop="username">
              <el-input
                v-model="form.username"
                data-testid="login-username"
                placeholder="请输入账号"
                autocomplete="username"
                clearable
                :prefix-icon="UserIcon"
              />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="form.password"
                data-testid="login-password"
                type="password"
                show-password
                placeholder="请输入密码"
                autocomplete="current-password"
                clearable
                :prefix-icon="LockIcon"
              />
            </el-form-item>
            <p
              v-if="errorMsg"
              class="login-error"
              data-testid="login-error"
              role="alert"
            >
              {{ errorMsg }}
            </p>
            <el-button
              type="primary"
              size="large"
              class="login-btn"
              data-testid="login-submit"
              :loading="loading"
              @click="onSubmit"
            >
              登录
            </el-button>
          </el-form>
        </div>
      </div>
    </div>

    <div class="login-footer">
      © {{ copyrightYear }} {{ copyright }}
      <template v-if="author"> · 作者 {{ author }}</template>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.login-page {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 100%;
  min-height: 100vh;
  overflow: hidden;
  background-color: var(--el-bg-color-page);
}

.login-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  user-select: none;
}

.login-theme {
  position: absolute;
  top: 18px;
  right: 24px;
  z-index: 3;

  &__btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 32px;
    height: 32px;
    font-size: 16px;
    color: var(--el-text-color-regular);
    cursor: pointer;
    background-color: var(--el-bg-color);
    border: 1px solid var(--el-border-color-light);
    border-radius: 999px;
    transition: color var(--el-transition-duration);

    &:hover {
      color: var(--el-color-primary);
    }
  }
}

.login-body {
  position: relative;
  z-index: 2;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 420px;
  gap: 64px;
  align-items: center;
  width: 100%;
  max-width: 1024px;
  min-height: 100vh;
  padding: 72px 40px 96px;
  margin: 0 auto;
}

.login-intro {
  max-width: 560px;
}

.login-logo {
  display: flex;
  align-items: center;
  margin-bottom: 20px;

  /* 医院 Logo 由后台医院管理上传：放大展示，回退内置标识 */
  img,
  :deep(svg) {
    max-width: 280px;
    max-height: 88px;
    object-fit: contain;
  }

  &__fallback {
    width: 280px;
    height: auto;
  }
}

.login-title {
  margin: 0 0 18px;
  font-size: 44px;
  font-weight: 700;
  line-height: 1.2;
  color: var(--el-text-color-primary);
  letter-spacing: 2px;
}

.login-desc {
  max-width: 520px;
  margin: 0 0 24px;
  font-size: 15px;
  line-height: 1.9;
  color: var(--el-text-color-regular);
}

.login-features {
  padding: 0;
  margin: 0;
  list-style: none;

  li {
    position: relative;
    padding-left: 22px;
    margin-bottom: 12px;
    font-size: 14px;
    line-height: 1.6;
    color: var(--el-text-color-regular);
  }

  li::before {
    position: absolute;
    top: 7px;
    left: 0;
    width: 8px;
    height: 8px;
    content: "";
    background-color: var(--el-color-primary);
    border-radius: 50%;
  }
}

.login-panel-wrap {
  width: 100%;

  /* 卡片淡入 + 上移，50ms 延迟，轻量不抢眼 */
  animation: login-rise 0.45s ease-out 50ms both;
}

.login-panel {
  width: 100%;
  padding: 32px 28px 26px;
  background-color: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 16px;
  box-shadow: var(--el-box-shadow-light);
  backdrop-filter: blur(6px);
}

.login-panel-head {
  margin-bottom: 24px;
  text-align: center;
}

.login-panel-title {
  font-size: 22px;
  font-weight: 600;
  line-height: 1.4;
  color: var(--el-text-color-primary);
}

.login-btn {
  width: 100%;
  margin-top: 4px;
  letter-spacing: 6px;
}

.login-error {
  margin: -4px 0 12px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-color-danger);
}

.login-footer {
  position: absolute;
  right: 0;
  bottom: 18px;
  left: 0;
  z-index: 2;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

@keyframes login-rise {
  from {
    opacity: 0;
    transform: translateY(100px);
  }

  to {
    opacity: 1;
    transform: none;
  }
}

/* 背景插画：全部使用 Element Plus 令牌，随主题色与暗色模式自适应 */
.bg-grid-line {
  fill: none;
  stroke: var(--el-color-primary-light-7);
  stroke-width: 1;
}

.bg-grid {
  opacity: 0.28;
}

.bg-dot {
  fill: var(--el-color-primary-light-6);
}

.bg-dots {
  opacity: 0.35;
}

.bg-cross-mark {
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 2;
  stroke-linecap: round;
}

.bg-crosses {
  opacity: 0.32;
}

.bg-ring circle {
  opacity: 0.4;
  fill: none;
  stroke: var(--el-color-primary-light-7);
  stroke-width: 1.5;
}

.bg-ripple circle {
  opacity: 0.32;
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 1;
}

.bg-wave {
  opacity: 0.7;
  fill: var(--el-color-primary-light-9);
}

.bg-ecg {
  opacity: 0.4;
  fill: none;
  stroke: var(--el-color-primary-light-5);
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.bg-molecule path {
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 1.5;
}

.bg-molecule circle {
  opacity: 0.75;
  fill: var(--el-color-primary-light-4);
}

.bg-molecule {
  opacity: 0.42;
}

.bg-flow path {
  fill: none;
  stroke: var(--el-color-primary-light-5);
  stroke-width: 1.5;
  stroke-dasharray: 6 8;
}

.bg-flow circle {
  opacity: 0.8;
  fill: var(--el-color-primary-light-4);
}

.bg-flow {
  opacity: 0.5;
}

.bg-cross path {
  opacity: 0.35;
  fill: none;
  stroke: var(--el-color-primary-light-5);
  stroke-width: 4;
  stroke-linecap: round;
}

@media (width <= 1024px) {
  .login-body {
    display: flex;
    justify-content: center;
    padding: 96px 24px 80px;
  }

  .login-intro {
    display: none;
  }

  .login-panel-wrap {
    max-width: 420px;
  }
}
</style>
