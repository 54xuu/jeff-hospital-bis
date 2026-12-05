<script setup lang="ts">
import { onBeforeMount, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { useGlobal } from "@pureadmin/utils";
import { getConfig } from "@/config";
import { useDataThemeChange } from "@/layout/hooks/useDataThemeChange";
import { useUserStoreHook } from "@/store/modules/user";

defineOptions({
  name: "Login"
});

const router = useRouter();
const route = useRoute();
const { $storage } = useGlobal<GlobalPropertiesApi>();
const title = getConfig().Title ?? "医院基础信息系统";
const subtitle = getConfig("SubTitle") || "医院 · 科室 · 患者主数据管理平台";
const loginFooter = getConfig("LoginFooter");
const logoUrl = `${import.meta.env.BASE_URL}logo.svg`;

const form = reactive({
  username: "",
  password: ""
});
const loading = ref(false);
const errorMsg = ref("");

// 登录页不在布局层内，需自行按本地配置同步主题色与暗色模式，保证背景与卡片配色一致
onBeforeMount(() => {
  useDataThemeChange().dataThemeChange($storage.layout?.themeMode);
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
    <!-- 全屏医疗语义背景：医院建筑、十字盾牌、患者卡片、科室树、心电波形 -->
    <svg
      class="login-bg"
      viewBox="0 0 1440 900"
      preserveAspectRatio="xMidYMid slice"
      aria-hidden="true"
    >
      <!-- 底色光斑 -->
      <ellipse cx="720" cy="450" rx="660" ry="390" class="bg-soft" />
      <circle cx="128" cy="128" r="96" class="bg-soft-2" />
      <circle cx="1332" cy="792" r="112" class="bg-soft-2" />

      <!-- 医院建筑 -->
      <g>
        <path d="M56 760h468" class="ground" />
        <rect
          x="90"
          y="470"
          width="96"
          height="290"
          rx="8"
          class="panel-soft"
        />
        <rect
          x="354"
          y="470"
          width="96"
          height="290"
          rx="8"
          class="panel-soft"
        />
        <rect x="180" y="330" width="180" height="430" rx="10" class="panel" />
        <circle cx="270" cy="296" r="34" class="chip" />
        <path d="M270 278v36M252 296h36" class="stroke-primary" />
        <rect x="204" y="360" width="32" height="26" rx="4" class="window" />
        <rect x="254" y="360" width="32" height="26" rx="4" class="window" />
        <rect x="304" y="360" width="32" height="26" rx="4" class="window" />
        <rect x="204" y="410" width="32" height="26" rx="4" class="window" />
        <rect x="254" y="410" width="32" height="26" rx="4" class="window" />
        <rect x="304" y="410" width="32" height="26" rx="4" class="window" />
        <rect x="204" y="460" width="32" height="26" rx="4" class="window" />
        <rect x="254" y="460" width="32" height="26" rx="4" class="window" />
        <rect x="304" y="460" width="32" height="26" rx="4" class="window" />
        <rect x="204" y="510" width="32" height="26" rx="4" class="window" />
        <rect x="254" y="510" width="32" height="26" rx="4" class="window" />
        <rect x="304" y="510" width="32" height="26" rx="4" class="window" />
        <rect x="204" y="560" width="32" height="26" rx="4" class="window" />
        <rect x="254" y="560" width="32" height="26" rx="4" class="window" />
        <rect x="304" y="560" width="32" height="26" rx="4" class="window" />
        <rect x="204" y="610" width="32" height="26" rx="4" class="window" />
        <rect x="254" y="610" width="32" height="26" rx="4" class="window" />
        <rect x="304" y="610" width="32" height="26" rx="4" class="window" />
        <rect
          x="112"
          y="510"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="112"
          y="560"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="112"
          y="610"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="112"
          y="660"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="376"
          y="510"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="376"
          y="560"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="376"
          y="610"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect
          x="376"
          y="660"
          width="52"
          height="24"
          rx="4"
          class="window-soft"
        />
        <rect x="236" y="664" width="68" height="96" rx="8" class="door" />
        <path d="M270 664v96" class="stroke-soft" />
        <text x="270" y="244" text-anchor="middle" class="label">医院</text>
      </g>

      <!-- 医疗十字盾牌 -->
      <g>
        <path
          d="M1180 72l56 22v50c0 34-24 58-56 68-32-10-56-34-56-68V94z"
          class="panel-soft"
        />
        <path d="M1180 112v40M1160 132h40" class="stroke-primary" />
      </g>

      <!-- 患者卡片（敏感字段以虚线示意脱敏） -->
      <g>
        <rect x="1000" y="240" width="320" height="210" rx="18" class="panel" />
        <circle cx="1034" cy="276" r="15" class="chip" />
        <path d="M1034 268v16M1026 276h16" class="stroke-primary" />
        <text x="1060" y="282" class="label">患者</text>
        <circle cx="1056" cy="338" r="26" class="chip" />
        <circle cx="1056" cy="330" r="9" class="icon-fill" />
        <path d="M1040 356a16 16 0 0 1 32 0" class="stroke-mid" />
        <rect
          x="1096"
          y="322"
          width="112"
          height="12"
          rx="6"
          class="line-strong"
        />
        <rect
          x="1096"
          y="346"
          width="164"
          height="10"
          rx="5"
          class="line-soft"
        />
        <path d="M1024 388h272" class="divider" />
        <rect
          x="1024"
          y="404"
          width="72"
          height="10"
          rx="5"
          class="line-soft"
        />
        <path d="M1112 409h172" class="masked" />
        <rect
          x="1024"
          y="426"
          width="72"
          height="10"
          rx="5"
          class="line-soft"
        />
        <path d="M1112 431h136" class="masked" />
      </g>

      <!-- 科室树 -->
      <g>
        <rect x="1060" y="490" width="300" height="230" rx="18" class="panel" />
        <circle cx="1094" cy="526" r="15" class="chip" />
        <path d="M1094 518v16M1086 526h16" class="stroke-primary" />
        <text x="1120" y="532" class="label">科室</text>
        <rect x="1084" y="562" width="18" height="18" rx="5" class="chip" />
        <rect
          x="1114"
          y="566"
          width="120"
          height="10"
          rx="5"
          class="line-strong"
        />
        <path d="M1093 580v112" class="flow" />
        <path d="M1093 606h14" class="flow" />
        <rect x="1114" y="597" width="18" height="18" rx="5" class="chip" />
        <rect
          x="1144"
          y="601"
          width="96"
          height="10"
          rx="5"
          class="line-soft"
        />
        <path d="M1123 615v56" class="flow" />
        <path d="M1123 643h14" class="flow" />
        <rect x="1144" y="634" width="18" height="18" rx="5" class="chip" />
        <rect
          x="1174"
          y="638"
          width="84"
          height="10"
          rx="5"
          class="line-soft"
        />
        <path d="M1093 680h14" class="flow" />
        <rect x="1114" y="671" width="18" height="18" rx="5" class="chip" />
        <rect
          x="1144"
          y="675"
          width="108"
          height="10"
          rx="5"
          class="line-soft"
        />
      </g>

      <!-- 心电波形 -->
      <path
        d="M0 836H260L278 810L300 862L324 752L350 874L370 828H520L538 810L560 862L584 752L610 874L630 828H900L918 810L940 862L964 752L990 874L1010 828H1440"
        class="ecg"
      />

      <!-- 点缀：十字与圆点 -->
      <path d="M472 214v16M464 222h16" class="cross-soft" />
      <path d="M1326 452v16M1318 460h16" class="cross-soft" />
      <path d="M944 624v14M937 631h14" class="cross-soft" />
      <path d="M148 214v14M141 221h14" class="cross-soft" />
      <circle cx="616" cy="112" r="7" class="dot" />
      <circle cx="868" cy="150" r="5" class="dot" />
      <circle cx="1010" cy="160" r="8" class="dot" />
      <circle cx="520" cy="700" r="6" class="dot" />
      <circle cx="946" cy="760" r="6" class="dot" />
    </svg>

    <section class="login-panel">
      <div class="login-card">
        <div class="login-brand">
          <img
            class="login-brand__logo"
            :src="logoUrl"
            alt=""
            aria-hidden="true"
          />
          <div class="login-brand__text">
            <h1 class="login-brand__title">{{ title }}</h1>
            <p class="login-brand__subtitle">
              {{ subtitle }}
            </p>
          </div>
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
  </div>
</template>

<style lang="scss" scoped>
.login {
  position: relative;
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
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 24px;
}

.login-footer {
  margin-top: 16px;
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
  box-shadow: var(--el-box-shadow-light);
}

.login-brand {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-bottom: 26px;

  &__logo {
    flex-shrink: 0;
    width: 48px;
    height: 48px;
  }

  &__text {
    min-width: 0;
  }

  &__title {
    margin: 0;
    font-size: 22px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  &__subtitle {
    margin: 4px 0 0;
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }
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

/* 背景插画：全部使用 Element Plus 令牌，随主题色与暗色模式自适应 */
.bg-soft {
  fill: var(--el-color-primary-light-9);
}

.bg-soft-2 {
  opacity: 0.55;
  fill: var(--el-color-primary-light-8);
}

.panel {
  fill: var(--el-bg-color);
  stroke: var(--el-border-color-light);
  stroke-width: 1.5;
}

.panel-soft {
  fill: var(--el-color-primary-light-9);
  stroke: var(--el-color-primary-light-7);
  stroke-width: 1.5;
}

.chip {
  fill: var(--el-color-primary-light-8);
  stroke: var(--el-color-primary-light-6);
  stroke-width: 1.5;
}

.window {
  fill: var(--el-color-primary-light-7);
}

.window-soft {
  fill: var(--el-color-primary-light-8);
}

.door {
  fill: var(--el-color-primary-light-8);
  stroke: var(--el-color-primary-light-6);
  stroke-width: 1.5;
}

.line-strong {
  fill: var(--el-color-primary-light-5);
}

.line-soft {
  fill: var(--el-border-color-lighter);
}

.icon-fill {
  fill: var(--el-color-primary-light-5);
}

.stroke-primary {
  fill: none;
  stroke: var(--el-color-primary);
  stroke-width: 4;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.stroke-mid {
  fill: none;
  stroke: var(--el-color-primary-light-5);
  stroke-width: 2.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.stroke-soft {
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 2;
  stroke-linecap: round;
}

.flow {
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 2;
  stroke-linecap: round;
  stroke-dasharray: 5 6;
}

.masked {
  fill: none;
  stroke: var(--el-color-primary-light-5);
  stroke-width: 4;
  stroke-linecap: round;
  stroke-dasharray: 2 10;
}

.divider {
  fill: none;
  stroke: var(--el-border-color-lighter);
  stroke-width: 1.5;
}

.ground {
  fill: none;
  stroke: var(--el-color-primary-light-7);
  stroke-width: 2.5;
  stroke-linecap: round;
}

.ecg {
  fill: none;
  stroke: var(--el-color-primary-light-5);
  stroke-width: 3;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.cross-soft {
  fill: none;
  stroke: var(--el-color-primary-light-6);
  stroke-width: 4;
  stroke-linecap: round;
}

.dot {
  fill: var(--el-color-primary-light-7);
}

.label {
  font-size: 15px;
  fill: var(--el-text-color-secondary);
}

@media (width <= 768px) {
  .login-panel {
    padding: 16px;
  }

  .login-footer {
    margin-top: 16px;
    font-size: 12px;
    color: var(--el-text-color-secondary);
    text-align: center;
  }

  .login-card {
    padding: 28px 24px;
    border-radius: 16px;
  }

  .login-brand__title {
    font-size: 20px;
  }
}
</style>
