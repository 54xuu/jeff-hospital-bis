<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessageBox } from "element-plus";
import dayjs from "dayjs";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import {
  getJobList,
  getJobLogs,
  runJob,
  updateJobStatus,
  type JobItem,
  type JobLogItem
} from "@/api/modules/ops";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({ name: "OpsJob" });

const canSave = hasPerms("system:job:save");
const canRun = hasPerms("system:job:run");

const jobColumns: Array<BisTableColumn> = [
  { prop: "name", label: "任务名称", minWidth: 150 },
  { prop: "code", label: "编码", width: 150 },
  { prop: "cron", label: "Cron", width: 140 },
  { prop: "status", label: "状态", width: 90, slot: "status" },
  { prop: "lastRunAt", label: "最近执行", width: 180, slot: "lastRunAt" },
  {
    prop: "operation",
    label: "操作",
    width: 190,
    fixed: "right",
    slot: "operation"
  }
];
const logColumns: Array<BisTableColumn> = [
  { prop: "jobName", label: "任务", width: 150 },
  { prop: "triggerType", label: "触发", width: 90 },
  { prop: "startTime", label: "开始时间", width: 180, slot: "startTime" },
  { prop: "durationMs", label: "耗时(ms)", width: 100 },
  { prop: "result", label: "结果", width: 90, slot: "result" },
  { prop: "message", label: "说明", minWidth: 240, showOverflowTooltip: true }
];

const jobs = ref<Array<JobItem>>([]);
const jobsLoading = ref(false);
const logs = ref<Array<JobLogItem>>([]);
const logsLoading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);
const currentJob = ref<string | undefined>(undefined);

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function loadJobs() {
  jobsLoading.value = true;
  try {
    jobs.value = await getJobList();
  } catch (error) {
    message((error as Error)?.message || "加载任务失败", { type: "error" });
  } finally {
    jobsLoading.value = false;
  }
}

async function loadLogs() {
  logsLoading.value = true;
  try {
    const page = await getJobLogs({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      jobCode: currentJob.value
    });
    logs.value = page.list;
    total.value = page.total;
  } catch (error) {
    message((error as Error)?.message || "加载任务日志失败", { type: "error" });
  } finally {
    logsLoading.value = false;
  }
}

async function toggleStatus(row: JobItem) {
  const next = row.status === 1 ? 0 : 1;
  try {
    await updateJobStatus(row.id, next);
    message(next === 1 ? "任务已启用" : "任务已停用", { type: "success" });
    await loadJobs();
  } catch (error) {
    message((error as Error)?.message || "操作失败", { type: "error" });
  }
}

async function runNow(row: JobItem) {
  try {
    await ElMessageBox.confirm(`立即执行任务「${row.name}」？`, "立即执行", {
      type: "warning"
    });
    const log = await runJob(row.code);
    message(
      log.result === "SUCCESS"
        ? `执行成功：${log.message ?? ""}`
        : `执行失败：${log.message ?? ""}`,
      {
        type: log.result === "SUCCESS" ? "success" : "error"
      }
    );
    currentJob.value = row.code;
    pageNo.value = 1;
    await Promise.all([loadJobs(), loadLogs()]);
  } catch (error) {
    if (error !== "cancel")
      message((error as Error)?.message || "执行失败", { type: "error" });
  }
}

onMounted(async () => {
  await loadJobs();
  await loadLogs();
});
</script>

<template>
  <div class="ops-page">
    <BisPageHeader
      title="定时任务"
      description="任务由后端按 Cron 扫描执行；执行结果写入任务日志。"
    />
    <el-card shadow="never" class="mb-4">
      <BisDataTable
        :data="jobs"
        :columns="jobColumns"
        :loading="jobsLoading"
        :show-pagination="false"
      >
        <template #status="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{
            row.status === 1 ? "启用" : "停用"
          }}</el-tag>
        </template>
        <template #lastRunAt="{ row }">{{
          formatTime(row.lastRunAt)
        }}</template>
        <template #operation="{ row }">
          <el-button
            v-if="canRun"
            link
            type="primary"
            @click="runNow(row as JobItem)"
            >立即执行</el-button
          >
          <el-button
            v-if="canSave"
            link
            type="warning"
            @click="toggleStatus(row as JobItem)"
          >
            {{ row.status === 1 ? "停用" : "启用" }}
          </el-button>
        </template>
      </BisDataTable>
    </el-card>

    <el-card shadow="never">
      <template #header>执行日志</template>
      <BisDataTable
        :data="logs"
        :columns="logColumns"
        :loading="logsLoading"
        :page-no="pageNo"
        :page-size="pageSize"
        :total="total"
        @update:page-no="v => ((pageNo = v), loadLogs())"
        @update:page-size="v => ((pageSize = v), (pageNo = 1), loadLogs())"
        @change="loadLogs"
      >
        <template #startTime="{ row }">{{
          formatTime(row.startTime)
        }}</template>
        <template #result="{ row }">
          <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'">{{
            row.result
          }}</el-tag>
        </template>
      </BisDataTable>
    </el-card>
  </div>
</template>

<style scoped>
.ops-page {
  padding: 16px;
}

.mb-4 {
  margin-bottom: 16px;
}
</style>
