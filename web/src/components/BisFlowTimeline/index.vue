<script setup lang="ts">
import { computed } from "vue";
import dayjs from "dayjs";
import type { FlowInstance } from "@/api/modules/flow";

defineOptions({ name: "BisFlowTimeline" });

const props = defineProps<{ instance?: FlowInstance | null }>();

const statusLabels: Record<string, string> = {
  RUNNING: "审核中",
  APPROVED: "已通过",
  REJECTED: "已驳回",
  CANCELLED: "已撤回"
};

const items = computed(() =>
  (props.instance?.history ?? []).map(task => ({
    id: task.id,
    nodeName: task.nodeName,
    approver: task.approverName || "—",
    status: task.status,
    comment: task.comment,
    time: task.handleTime || task.submitTime
  }))
);

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

function tagType(status: string) {
  if (status === "APPROVED") return "success";
  if (status === "REJECTED") return "danger";
  if (status === "CANCELLED") return "info";
  return "warning";
}
</script>

<template>
  <div class="flow-timeline">
    <el-descriptions
      v-if="instance"
      :column="2"
      border
      size="small"
      class="mb-3"
    >
      <el-descriptions-item label="单据">{{
        instance.title
      }}</el-descriptions-item>
      <el-descriptions-item label="状态">
        <el-tag :type="tagType(instance.status)">{{
          statusLabels[instance.status] || instance.status
        }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="发起人">{{
        instance.initiatorName || "—"
      }}</el-descriptions-item>
      <el-descriptions-item label="提交时间">{{
        formatTime(instance.submitTime)
      }}</el-descriptions-item>
    </el-descriptions>
    <el-timeline v-if="items.length">
      <el-timeline-item
        v-for="item in items"
        :key="item.id"
        :timestamp="formatTime(item.time)"
        :type="
          item.status === 'PENDING'
            ? 'primary'
            : item.status === 'APPROVED'
              ? 'success'
              : item.status === 'REJECTED'
                ? 'danger'
                : 'info'
        "
      >
        <div class="node-name">{{ item.nodeName }}</div>
        <div class="node-meta">
          审核人：{{ item.approver }}
          <el-tag size="small" :type="tagType(item.status)" class="ml-2">{{
            item.status
          }}</el-tag>
        </div>
        <div v-if="item.comment" class="node-comment">
          意见：{{ item.comment }}
        </div>
      </el-timeline-item>
    </el-timeline>
    <el-empty v-else description="暂无流转记录" :image-size="60" />
  </div>
</template>

<style scoped>
.flow-timeline .mb-3 {
  margin-bottom: 12px;
}

.node-name {
  font-weight: 600;
}

.node-meta {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.node-comment {
  margin-top: 4px;
  font-size: 13px;
}

.ml-2 {
  margin-left: 8px;
}
</style>
