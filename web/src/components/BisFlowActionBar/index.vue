<script setup lang="ts">
defineOptions({ name: "BisFlowActionBar" });

defineProps<{
  /** 是否显示审批动作（通过/驳回） */
  canApprove?: boolean;
  /** 是否显示撤回 */
  canWithdraw?: boolean;
  loading?: boolean;
}>();

const emit = defineEmits<{
  approve: [];
  reject: [];
  withdraw: [];
}>();
</script>

<template>
  <div class="flow-action-bar">
    <el-button
      v-if="canApprove"
      type="success"
      :loading="loading"
      @click="emit('approve')"
      >通过</el-button
    >
    <el-button
      v-if="canApprove"
      type="danger"
      :loading="loading"
      @click="emit('reject')"
      >驳回</el-button
    >
    <el-button v-if="canWithdraw" :loading="loading" @click="emit('withdraw')"
      >撤回</el-button
    >
    <slot />
  </div>
</template>

<style scoped>
.flow-action-bar {
  display: flex;
  gap: 8px;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
