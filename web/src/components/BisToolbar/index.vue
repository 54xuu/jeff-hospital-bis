<script setup lang="ts">
defineProps({
  /** 是否显示「新增」按钮 */
  showCreate: {
    type: Boolean,
    default: true
  }
});

defineEmits<{
  (e: "search"): void;
  (e: "create"): void;
}>();
</script>

<template>
  <div class="bis-toolbar">
    <div class="bis-toolbar__search">
      <slot />
    </div>
    <div class="bis-toolbar__actions">
      <el-button type="primary" @click="$emit('search')">查询</el-button>
      <el-button
        v-if="showCreate"
        type="primary"
        plain
        @click="$emit('create')"
      >
        新增
      </el-button>
      <slot name="actions" />
    </div>
  </div>
</template>

<style lang="scss" scoped>
.bis-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;

  &__search,
  &__actions {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: center;
  }

  /* 搜索控件统一宽度：输入框 / 下拉 200px，日期范围 240px */
  :deep(.el-input),
  :deep(.el-select) {
    width: 200px;
  }

  :deep(.el-date-editor--daterange) {
    width: 240px;
  }
}
</style>
