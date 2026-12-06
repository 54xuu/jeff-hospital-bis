<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { ElMessageBox } from "element-plus";
import dayjs from "dayjs";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFlowTimeline from "@/components/BisFlowTimeline/index.vue";
import BisFlowActionBar from "@/components/BisFlowActionBar/index.vue";
import {
  approveFlow,
  batchApproveFlow,
  getFlowDetail,
  getFlowDone,
  getFlowMine,
  getFlowTodo,
  rejectFlow,
  withdrawFlow,
  type FlowInstance,
  type FlowTask
} from "@/api/modules/flow";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({ name: "FlowCenter" });

const activeTab = ref<"todo" | "done" | "mine">("todo");
const canApprove = hasPerms("flow:approve");
const canSubmit = hasPerms("flow:submit");

const taskColumns: Array<BisTableColumn> = [
  { prop: "title", label: "单据", minWidth: 200, showOverflowTooltip: true },
  { prop: "nodeName", label: "当前节点", width: 140 },
  { prop: "initiatorName", label: "发起人", width: 120 },
  { prop: "submitTime", label: "提交时间", width: 180, slot: "submitTime" },
  { prop: "status", label: "状态", width: 90, slot: "status" },
  {
    prop: "operation",
    label: "操作",
    width: 160,
    fixed: "right",
    slot: "operation"
  }
];
const instanceColumns: Array<BisTableColumn> = [
  { prop: "title", label: "单据", minWidth: 220, showOverflowTooltip: true },
  { prop: "currentSeq", label: "当前节点", width: 100 },
  { prop: "submitTime", label: "提交时间", width: 180, slot: "submitTime" },
  { prop: "status", label: "状态", width: 100, slot: "inStatus" },
  {
    prop: "operation",
    label: "操作",
    width: 160,
    fixed: "right",
    slot: "operation"
  }
];

const list = ref<Array<any>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);
const selection = ref<Array<FlowTask>>([]);

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<FlowInstance | null>(null);
const acting = ref(false);
const currentTask = ref<FlowTask | null>(null);

const statusLabels: Record<string, string> = {
  RUNNING: "审核中",
  APPROVED: "已通过",
  REJECTED: "已驳回",
  CANCELLED: "已撤回",
  PENDING: "待审",
  SUCCESS: "成功"
};

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

function statusTag(status: string) {
  if (status === "APPROVED" || status === "SUCCESS") return "success";
  if (status === "REJECTED") return "danger";
  if (status === "CANCELLED") return "info";
  return "warning";
}

async function loadData() {
  loading.value = true;
  try {
    const params = { pageNo: pageNo.value, pageSize: pageSize.value };
    if (activeTab.value === "mine") {
      const page = await getFlowMine(params);
      list.value = page.list;
      total.value = page.total;
    } else {
      const page =
        activeTab.value === "todo"
          ? await getFlowTodo(params)
          : await getFlowDone(params);
      list.value = page.list;
      total.value = page.total;
    }
  } catch (error) {
    message((error as Error)?.message || "加载流程失败", { type: "error" });
  } finally {
    loading.value = false;
  }
}

function switchTab(tab: "todo" | "done" | "mine") {
  activeTab.value = tab;
  pageNo.value = 1;
  selection.value = [];
  loadData();
}

async function openDetail(instanceId: string, task?: FlowTask) {
  detailVisible.value = true;
  detailLoading.value = true;
  currentTask.value = task ?? null;
  try {
    detail.value = await getFlowDetail(instanceId);
  } catch (error) {
    message((error as Error)?.message || "加载流程详情失败", { type: "error" });
  } finally {
    detailLoading.value = false;
  }
}

async function handleApprove() {
  if (!currentTask.value) return;
  try {
    const { value } = await ElMessageBox.prompt("审核意见（可留空）", "通过", {
      inputPlaceholder: "同意",
      confirmButtonText: "通过",
      cancelButtonText: "取消"
    });
    acting.value = true;
    await approveFlow({
      taskId: currentTask.value.id,
      comment: value || "同意"
    });
    message("已通过", { type: "success" });
    detailVisible.value = false;
    await loadData();
  } catch (error) {
    if (error !== "cancel")
      message((error as Error)?.message || "操作失败", { type: "error" });
  } finally {
    acting.value = false;
  }
}

async function handleReject() {
  if (!currentTask.value) return;
  try {
    const { value } = await ElMessageBox.prompt("请填写驳回意见", "驳回", {
      inputPlaceholder: "请说明驳回原因",
      confirmButtonText: "驳回",
      cancelButtonText: "取消",
      inputValidator: input =>
        input && input.trim() ? true : "驳回必须填写意见"
    });
    acting.value = true;
    await rejectFlow({ taskId: currentTask.value.id, comment: value });
    message("已驳回", { type: "success" });
    detailVisible.value = false;
    await loadData();
  } catch (error) {
    if (error !== "cancel")
      message((error as Error)?.message || "操作失败", { type: "error" });
  } finally {
    acting.value = false;
  }
}

async function handleWithdraw(instanceId: string) {
  try {
    await ElMessageBox.confirm(
      "撤回后流程结束，需要重新提交。确定撤回？",
      "撤回",
      { type: "warning" }
    );
    acting.value = true;
    await withdrawFlow(instanceId);
    message("已撤回", { type: "success" });
    detailVisible.value = false;
    await loadData();
  } catch (error) {
    if (error !== "cancel")
      message((error as Error)?.message || "操作失败", { type: "error" });
  } finally {
    acting.value = false;
  }
}

async function handleBatchApprove() {
  if (!selection.value.length) {
    message("请先勾选要审核的任务", { type: "warning" });
    return;
  }
  try {
    await ElMessageBox.confirm(
      `批量通过 ${selection.value.length} 条待办？`,
      "批量通过",
      { type: "warning" }
    );
    const failures = await batchApproveFlow({
      taskIds: selection.value.map(item => item.id),
      comment: "批量通过"
    });
    if (failures.length) {
      message(`部分失败：${failures.join("；")}`, { type: "warning" });
    } else {
      message("全部通过", { type: "success" });
    }
    selection.value = [];
    await loadData();
  } catch (error) {
    if (error !== "cancel")
      message((error as Error)?.message || "操作失败", { type: "error" });
  }
}

onMounted(loadData);
</script>

<template>
  <div class="flow-page">
    <BisPageHeader
      title="流程中心"
      description="待办、已办与我发起的单据；通过、驳回、撤回都在这里完成。基础系统不内置具体业务审批，业务模块接入后待办会出现在这里。"
    />
    <el-card shadow="never">
      <el-tabs :model-value="activeTab" @tab-change="switchTab(activeTab)">
        <el-tab-pane label="我的待办" name="todo" />
        <el-tab-pane label="我的已办" name="done" />
        <el-tab-pane label="我发起的" name="mine" />
      </el-tabs>
      <el-alert
        v-if="!loading && !list.length"
        type="info"
        :closable="false"
        show-icon
        title="暂无流程数据"
        description="通用审核引擎已就绪；业务模块接入审核并提交单据后，这里会显示对应的待办、已办或我发起的流程。"
      />

      <div v-if="activeTab === 'todo'" class="batch-bar">
        <el-button
          v-if="canApprove"
          type="primary"
          plain
          :disabled="!selection.length"
          @click="handleBatchApprove"
        >
          批量通过（{{ selection.length }}）
        </el-button>
        <el-button @click="loadData">刷新</el-button>
      </div>

      <BisDataTable
        v-if="activeTab !== 'mine'"
        :data="list"
        :columns="taskColumns"
        :loading="loading"
        :page-no="pageNo"
        :page-size="pageSize"
        :total="total"
        @selection-change="rows => (selection = rows as FlowTask[])"
        @update:page-no="v => ((pageNo = v), loadData())"
        @update:page-size="v => ((pageSize = v), (pageNo = 1), loadData())"
        @change="loadData"
      >
        <template #selection="{ row }">
          <el-checkbox
            v-if="row.status === 'PENDING'"
            :model-value="selection.some(item => item.id === row.id)"
            @change="
              checked =>
                checked
                  ? selection.push(row as unknown as FlowTask)
                  : (selection = selection.filter(item => item.id !== row.id))
            "
          />
        </template>
        <template #submitTime="{ row }">{{
          formatTime(row.submitTime)
        }}</template>
        <template #status="{ row }">
          <el-tag :type="statusTag(row.status)">{{
            statusLabels[row.status] || row.status
          }}</el-tag>
        </template>
        <template #operation="{ row }">
          <el-button
            link
            type="primary"
            @click="
              openDetail(row.instanceId as string, row as unknown as FlowTask)
            "
          >
            {{ row.status === "PENDING" ? "审核" : "查看" }}
          </el-button>
        </template>
      </BisDataTable>

      <BisDataTable
        v-else
        :data="list"
        :columns="instanceColumns"
        :loading="loading"
        :page-no="pageNo"
        :page-size="pageSize"
        :total="total"
        @update:page-no="v => ((pageNo = v), loadData())"
        @update:page-size="v => ((pageSize = v), (pageNo = 1), loadData())"
        @change="loadData"
      >
        <template #submitTime="{ row }">{{
          formatTime(row.submitTime)
        }}</template>
        <template #inStatus="{ row }">
          <el-tag :type="statusTag(row.status)">{{
            statusLabels[row.status] || row.status
          }}</el-tag>
        </template>
        <template #operation="{ row }">
          <el-button link type="primary" @click="openDetail(row.id as string)"
            >查看</el-button
          >
          <el-button
            v-if="canSubmit && row.status === 'RUNNING'"
            link
            type="warning"
            @click="handleWithdraw(row.id as string)"
          >
            撤回
          </el-button>
        </template>
      </BisDataTable>
    </el-card>

    <el-drawer v-model="detailVisible" title="流程详情" size="620px">
      <div v-loading="detailLoading">
        <BisFlowTimeline :instance="detail" />
        <BisFlowActionBar
          :can-approve="canApprove && currentTask?.status === 'PENDING'"
          :can-withdraw="
            canSubmit && detail?.status === 'RUNNING' && !currentTask
          "
          :loading="acting"
          @approve="handleApprove"
          @reject="handleReject"
          @withdraw="detail?.id && handleWithdraw(detail.id)"
        />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.flow-page {
  padding: 16px;
}

.batch-bar {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
}
</style>
