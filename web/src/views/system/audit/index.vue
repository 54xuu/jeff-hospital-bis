<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import dayjs from "dayjs";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import { getAuditPage, type AuditLogItem } from "@/api/modules/system";
import { auditExportUrl } from "@/api/modules/ops";
import { hasPerms } from "@/utils/auth";
import BisDictTag from "@/components/BisDictTag/index.vue";
import { message } from "@/utils/message";

defineOptions({
  name: "SystemAudit"
});

const canExport = hasPerms("system:audit:export");

/** 导出当前筛选条件下的审计日志（最多 1 万条） */
function handleExport() {
  const url = auditExportUrl({
    keyword: query.keyword || undefined,
    action: query.action || undefined,
    result: query.result,
    startTime: query.dateRange?.[0],
    endTime: query.dateRange?.[1]
  });
  window.open(url, "_blank");
}

const columns: Array<BisTableColumn> = [
  { prop: "createTime", label: "发生时间", width: 170, slot: "createTime" },
  { prop: "operator", label: "操作者", width: 130 },
  { prop: "action", label: "动作", width: 160, slot: "action" },
  { prop: "target", label: "对象", minWidth: 200, showOverflowTooltip: true },
  { prop: "result", label: "结果", width: 90, slot: "result" },
  { prop: "clientIp", label: "客户端 IP", width: 140 },
  {
    prop: "detail",
    label: "补充说明",
    minWidth: 220,
    showOverflowTooltip: true
  }
];

const query = reactive<{
  keyword: string;
  action: string;
  result?: string;
  dateRange?: [string, string];
}>({
  keyword: "",
  action: "",
  result: undefined,
  dateRange: undefined
});
const list = ref<Array<AuditLogItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function resultLabel(result?: string) {
  if (result === "SUCCESS") return "成功";
  if (result === "FAILURE") return "失败";
  return result || "—";
}

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function loadData() {
  loading.value = true;
  try {
    const result = await getAuditPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      keyword: query.keyword.trim() || undefined,
      action: query.action.trim() || undefined,
      result: query.result,
      startTime: query.dateRange?.[0],
      endTime: query.dateRange?.[1]
    });
    list.value = result.list ?? [];
    total.value = result.total ?? 0;
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pageNo.value = 1;
  void loadData();
}

function handlePageNo(value: number) {
  pageNo.value = value;
}

function handlePageSize(value: number) {
  pageSize.value = value;
  pageNo.value = 1;
}

onMounted(() => {
  void loadData();
});
</script>

<template>
  <div class="page">
    <BisPageHeader
      title="审计日志"
      description="登录、权限变更与患者数据访问记录，只读不可修改"
    />
    <el-card class="page-card">
      <BisToolbar :show-create="false" @search="handleSearch">
        <el-input
          v-model="query.keyword"
          placeholder="操作者 / 动作 / 对象标识"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-input
          v-model="query.action"
          placeholder="动作标识（精确匹配）"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="query.result"
          placeholder="结果"
          clearable
          @change="handleSearch"
        >
          <el-option label="成功" value="SUCCESS" />
          <el-option label="失败" value="FAILURE" />
        </el-select>
        <el-date-picker
          v-model="query.dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          clearable
          @change="handleSearch"
        />
        <el-button v-if="canExport" @click="handleExport">导出 Excel</el-button>
      </BisToolbar>

      <BisDataTable
        :data="list"
        :columns="columns"
        :loading="loading"
        :page-no="pageNo"
        :page-size="pageSize"
        :total="total"
        @update:page-no="handlePageNo"
        @update:page-size="handlePageSize"
        @change="loadData"
      >
        <template #createTime="{ row }">
          {{ formatTime(row.createTime) }}
        </template>
        <template #action="{ row }">
          <BisDictTag type-code="audit_action" :value="row.action" />
        </template>
        <template #result="{ row }">
          <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'">
            {{ resultLabel(row.result) }}
          </el-tag>
        </template>
      </BisDataTable>
    </el-card>
  </div>
</template>
