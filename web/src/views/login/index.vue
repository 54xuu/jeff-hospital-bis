<script setup lang="ts">
import { computed, onBeforeMount, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useGlobal } from "@pureadmin/utils";
import { getConfig } from "@/config";
import { useDataThemeChange } from "@/layout/hooks/useDataThemeChange";
import { useUserStoreHook } from "@/store/modules/user";
import BisBrandLogo from "@/components/BisBrandLogo/index.vue";
import { getPublicHospitals } from "@/api/modules/hospital";

defineOptions({
  name: "Login"
});

const router = useRouter();
const route = useRoute();
const { $storage } = useGlobal<GlobalPropertiesApi>();
const subtitle = getConfig("SubTitle") || "医院 · 科室 · 患者主数据管理平台";
const loginFooter = getConfig("LoginFooter");
const copyright = getConfig("Copyright") || "BIS 医院基础信息系统";
const author = getConfig("Author") || "Jeff";
const copyrightYear = new Date().getFullYear();

const form = reactive({
  username: "",
  password: ""
});
const loading = ref(false);
const errorMsg = ref("");
/** 默认医院的 Logo；为空或加载失败时回退到内置横向 Logo */
const hospitalLogoUrl = ref("");
const hospitalLogoFailed = ref(false);
const showDefaultLogo = computed(
  () => !hospitalLogoUrl.value || hospitalLogoFailed.value
);

// 登录页不在布局层内，需自行按本地配置同步主题色与暗色模式，保证背景与卡片配色一致
onBeforeMount(() => {
  useDataThemeChange().dataThemeChange($storage.layout?.themeMode);
});

onMounted(async () => {
  try {
    const hospitals = await getPublicHospitals();
    hospitalLogoUrl.value = hospitals[0]?.logoUrl ?? "";
  } catch {
    // 院区接口不可用时静默回退默认 Logo，不阻塞登录
    hospitalLogoUrl.value = "";
  }
});

/** 只接受站内相对路径，避免登录后被重定向到外部站点 */
function resolveRedirect() {
  const raw = String(route.query.redirect ?? "");
  return raw.startsWith("/") && !raw.startsWith("//") ? raw : "/";
}

async function onSubmit() {
  const username = form.username.trim();
  if (!username || !form.password) {
    errorMsg.value = "请输入用户名和密码";
    return;
  }
  loading.value = true;
  errorMsg.value = "";
  try {
    const snapshot = await useUserStoreHook().loginByUsername({
      username,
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
  <div class="login">
    <!-- 极简医疗线条背景：低对比，登录卡片是唯一焦点 -->
    <svg
      class="login-bg"
      viewBox="0 0 1440 900"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id="login-base" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stop-color="var(--el-color-primary-light-9)" />
          <stop offset="65%" stop-color="var(--el-bg-color-page)" />
          <stop offset="100%" stop-color="var(--el-color-primary-light-9)" />
        </linearGradient>
        <pattern
          id="login-grid"
          width="48"
          height="48"
          patternUnits="userSpaceOnUse"
        >
          <path d="M48 0H0V48" class="bg-grid-line" />
        </pattern>
        <radialGradient id="login-glow" cx="50%" cy="38%" r="60%">
          <stop
            offset="0%"
            stop-color="var(--el-color-primary-light-8)"
            stop-opacity="0.7"
          />
          <stop
            offset="100%"
            stop-color="var(--el-color-primary-light-9)"
            stop-opacity="0"
          />
        </radialGradient>
        <pattern
          id="win-main"
          width="70"
          height="52"
          patternUnits="userSpaceOnUse"
        >
          <rect x="18" y="16" width="30" height="20" rx="3" class="window" />
        </pattern>
        <pattern
          id="win-wing"
          width="62"
          height="48"
          patternUnits="userSpaceOnUse"
        >
          <rect x="16" y="14" width="26" height="18" rx="3" class="window" />
        </pattern>
        <pattern
          id="win-far"
          width="54"
          height="42"
          patternUnits="userSpaceOnUse"
        >
          <rect
            x="14"
            y="12"
            width="22"
            height="16"
            rx="3"
            class="window window--far"
          />
        </pattern>
      </defs>

      <rect width="1440" height="900" fill="url(#login-base)" />
      <rect width="1440" height="900" fill="url(#login-glow)" />
      <rect width="1440" height="900" fill="url(#login-grid)" class="bg-grid" />

      <!-- 远景建筑 -->
      <g class="building-far">
        <rect x="60" y="470" width="180" height="310" rx="8" />
        <rect x="1200" y="470" width="180" height="310" rx="8" />
        <rect x="250" y="540" width="120" height="240" rx="6" />
        <rect x="1070" y="540" width="120" height="240" rx="6" />
      </g>
      <rect
        x="76"
        y="494"
        width="148"
        height="220"
        fill="url(#win-far)"
        class="windows"
      />
      <rect
        x="1216"
        y="494"
        width="148"
        height="220"
        fill="url(#win-far)"
        class="windows"
      />

      <!-- 医院主楼与两翼 -->
      <g class="building">
        <rect x="560" y="220" width="320" height="560" rx="10" />
        <rect x="340" y="380" width="220" height="400" rx="10" />
        <rect x="880" y="380" width="220" height="400" rx="10" />
      </g>
      <rect
        x="580"
        y="250"
        width="280"
        height="420"
        fill="url(#win-main)"
        class="windows"
      />
      <rect
        x="356"
        y="404"
        width="188"
        height="250"
        fill="url(#win-wing)"
        class="windows"
      />
      <rect
        x="896"
        y="404"
        width="188"
        height="250"
        fill="url(#win-wing)"
        class="windows"
      />

      <!-- 楼顶医疗十字 -->
      <g class="roof-cross">
        <rect x="690" y="160" width="60" height="60" rx="12" />
        <path d="M720 174v32M704 190h32" class="cross-mark" />
      </g>

      <!-- 入口与雨棚 -->
      <rect x="640" y="688" width="160" height="14" rx="7" class="canopy" />
      <rect x="660" y="702" width="120" height="78" rx="8" class="entrance" />

      <!-- 地面与行道树 -->
      <path d="M0 780H1440" class="ground" />
      <rect x="0" y="780" width="1440" height="120" class="ground-fill" />
      <g class="tree">
        <rect x="196" y="716" width="8" height="64" rx="3" class="tree-trunk" />
        <circle cx="200" cy="700" r="34" class="tree-crown" />
        <circle cx="174" cy="716" r="24" class="tree-crown" />
        <circle cx="226" cy="716" r="24" class="tree-crown" />
      </g>
      <g class="tree">
        <rect
          x="1236"
          y="716"
          width="8"
          height="64"
          rx="3"
          class="tree-trunk"
        />
        <circle cx="1240" cy="700" r="34" class="tree-crown" />
        <circle cx="1214" cy="716" r="24" class="tree-crown" />
        <circle cx="1266" cy="716" r="24" class="tree-crown" />
      </g>

      <!-- 云朵 -->
      <g class="cloud">
        <ellipse cx="300" cy="150" rx="90" ry="26" />
        <ellipse cx="360" cy="138" rx="58" ry="20" />
        <ellipse cx="1160" cy="180" rx="100" ry="28" />
        <ellipse cx="1220" cy="166" rx="62" ry="20" />
      </g>
    </svg>

    <section class="login-panel">
      <div class="login-card">
        <div class="login-brand">
          <img
            v-if="!showDefaultLogo"
            class="login-brand__logo login-brand__logo--hospital"
            :src="hospitalLogoUrl"
            alt="医院 Logo"
            @error="hospitalLogoFailed = true"
          />
          <BisBrandLogo v-else class="login-brand__logo" />
          <p class="login-brand__subtitle">{{ subtitle }}</p>
        </div>

        <el-form :model="form" label-position="top" @submit.prevent="onSubmit">
          <el-form-item label="用户名">
            <el-input
              v-model="form.username"
              data-testid="login-username"
              placeholder="请输入用户名"
              autocomplete="username"
              size="large"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              data-testid="login-password"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              size="large"
              @keyup.enter="onSubmit"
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
            class="login-submit"
            data-testid="login-submit"
            :loading="loading"
            @click="onSubmit"
          >
            登录
          </el-button>
        </el-form>
        <p v-if="loginFooter" class="login-footer">{{ loginFooter }}</p>

        <p class="login-foot">医院内网系统 · 账号由信息科统一分配</p>
      </div>
    </section>

    <footer class="login-copyright">
      © {{ copyrightYear }} {{ copyright }} · 作者 {{ author }}
    </footer>
  </div>
</template>

<style lang="scss" scoped>
.login {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  overflow: hidden auto;
  background-color: var(--el-bg-color-page);
}

.login-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.login-panel {
  position: relative;
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.login-copyright {
  position: relative;
  z-index: 1;
  padding: 0 16px 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.login-card {
  width: min(420px, 100%);
  padding: 40px;
  background-color: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 20px;
  box-shadow: var(--el-box-shadow);
}

.login-brand {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: center;
  margin-bottom: 26px;

  &__logo {
    width: min(280px, 100%);
    height: auto;
  }

  &__logo--hospital {
    width: auto;
    max-width: min(280px, 100%);
    max-height: 64px;
    padding: 6px 10px;
    object-fit: contain;
    background-color: var(--el-color-white);
    border-radius: 8px;
  }

  &__subtitle {
    margin: 0;
    font-size: 13px;
    color: var(--el-text-color-secondary);
    text-align: center;
  }
}

.login-footer {
  margin-top: 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.login-error {
  margin: -4px 0 12px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-color-danger);
}

.login-submit {
  width: 100%;
  margin-top: 4px;
}

.login-foot {
  margin: 20px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

/* 背景插画：医院建筑群，全部使用 Element Plus 令牌，随主题色与暗色模式自适应 */
.bg-grid-line {
  fill: none;
  stroke: var(--el-color-primary-light-7);
  stroke-width: 1;
}

.bg-grid {
  opacity: 0.32;
}

.building {
  fill: var(--el-color-primary-light-9);
  stroke: var(--el-color-primary-light-6);
  stroke-width: 1.5;
}

.building-far {
  opacity: 0.72;
  fill: var(--el-color-primary-light-9);
  stroke: var(--el-color-primary-light-7);
  stroke-width: 1.2;
}

.windows {
  opacity: 0.55;
}

.window {
  fill: var(--el-color-primary-light-6);
}

.window--far {
  fill: var(--el-color-primary-light-7);
}

.roof-cross {
  fill: var(--el-color-primary-light-8);
  stroke: var(--el-color-primary-light-5);
  stroke-width: 2;
}

.cross-mark {
  fill: none;
  stroke: var(--el-color-primary);
  stroke-width: 6;
  stroke-linecap: round;
}

.canopy {
  opacity: 0.85;
  fill: var(--el-color-primary-light-7);
}

.entrance {
  fill: var(--el-color-primary-light-8);
  stroke: var(--el-color-primary-light-6);
  stroke-width: 1.5;
}

.ground {
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 2;
}

.ground-fill {
  opacity: 0.45;
  fill: var(--el-color-primary-light-9);
}

.tree-crown {
  opacity: 0.6;
  fill: var(--el-color-primary-light-7);
}

.tree-trunk {
  opacity: 0.6;
  fill: var(--el-color-primary-light-6);
}

.cloud {
  opacity: 0.8;
  fill: var(--el-color-primary-light-9);
}

@media (width <= 768px) {
  .login-panel {
    padding: 16px;
  }

  .login-card {
    padding: 28px 24px;
    border-radius: 16px;
  }

  .login-brand__logo {
    width: min(240px, 100%);
  }
}
</style>
