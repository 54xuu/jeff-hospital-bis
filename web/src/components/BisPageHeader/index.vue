<script setup lang="ts">
defineProps({
  /** 页面标题 */
  title: {
    type: String,
    required: true
  },
  /** 标题下方说明文字 */
  description: {
    type: String,
    default: ""
  }
});
</script>

<template>
  <div class="bis-page-header">
    <div class="bis-page-header__main">
      <h2 class="bis-page-header__title">{{ title }}</h2>
      <p v-if="description" class="bis-page-header__desc">
        {{ description }}
      </p>
    </div>
    <div class="bis-page-header__extra">
      <slot name="extra" />
    </div>
  </div>
</template>

<style lang="scss" scoped>
.bis-page-header {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: center;
  justify-content: space-between;

  &__title {
    margin: 0;
    font-size: 18px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  &__desc {
    margin: 4px 0 0;
    font-size: 13px;
    color: var(--el-text-color-regular);
  }

  &__extra {
    display: flex;
    gap: 8px;
    align-items: center;
  }
}
</style>
