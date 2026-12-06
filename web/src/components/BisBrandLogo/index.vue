<script setup lang="ts">
defineOptions({
  name: "BisBrandLogo"
});
</script>

<template>
  <svg
    class="bis-brand-logo"
    viewBox="0 0 380 72"
    role="img"
    aria-label="医院基础信息系统"
    xmlns="http://www.w3.org/2000/svg"
  >
    <!-- 沿用原 BIS 方标：蓝色圆角底 + 心电波形 + BIS 字母 -->
    <g transform="translate(2 6) scale(0.46875)">
      <rect x="4" y="4" width="120" height="120" rx="30" fill="#409EFF" />
      <path
        d="M22 42h26l8-18 12 36 10-24 6 6h22"
        fill="none"
        stroke="#FFFFFF"
        stroke-width="7"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <g
        fill="none"
        stroke="#FFFFFF"
        stroke-width="8"
        stroke-linecap="round"
        stroke-linejoin="round"
      >
        <path d="M32 70v32" />
        <path d="M32 70h9a8 8 0 0 1 0 16h-9" />
        <path d="M32 86h11a8 8 0 0 1 0 16h-11" />
        <path d="M64 70v32" />
        <path
          d="M98 76c-2-4-6-6-10-6-6 0-10 3-10 7 0 5 4 6 10 8 6 1 10 3 10 8 0 5-4 9-10 9-5 0-9-2-11-6"
        />
      </g>
    </g>
    <!-- 横向院名：单行中文，跟随主题文字色 -->
    <text
      x="84"
      y="45"
      fill="currentColor"
      font-size="26"
      font-weight="700"
      letter-spacing="1.5"
      font-family="'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', sans-serif"
    >
      医院基础信息系统
    </text>
  </svg>
</template>

<style lang="scss" scoped>
.bis-brand-logo {
  display: block;
  width: 100%;
  height: auto;
  color: var(--el-text-color-primary);
}
</style>
