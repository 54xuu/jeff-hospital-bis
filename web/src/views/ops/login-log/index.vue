<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import dayjs from "dayjs";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import { getAuditPage, type AuditLogItem } from "@/api/modules/system";
import { message } from "@/utils/message";

defineOptions({ name: "OpsLoginLog" });

const columns: Array<BisTableColumn> = [
  { prop: "createTime", label: "时间", width: 180, slot: "createTime" },
  { prop: "operator", label: "用户名", width: 140 },
  { prop: "result", label: "结果", width: 90, slot: "result" },
  { prop: "clientIp", label: "客户端 IP", width: 150 },
  { prop: "detail", label: "说明", minWidth: 220, showOverflowTooltip: true }
];

const query = reactive<{
  keyword: string;
  result?: string;
  dateRange?: [string, string];
}>({
  keyword: "",
  result: undefined,
  dateRange: undefined
});
const list = ref<Array<AuditLogItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function loadData() {
  loading.value = true;
  try {
    const page = await getAuditPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      action: "auth:login",
      keyword: query.keyword.trim() || undefined,
      result: query.result,
      startTime: query.dateRange?.[0],
      endTime: query.dateRange?.[1]
    });
    list.value = page.list;
    total.value = page.total;
  } catch (error) {
    message((error as Error)?.message || "加载登录日志失败", { type: "error" });
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pageNo.value = 1;
  loadData();
}

onMounted(loadData);
</script>

<template>
  <div class="ops-page">
    <BisPageHeader
      title="登录日志"
      description="登录成功与失败记录（含客户端 IP），来自审计日志。"
    />
    <el-card shadow="never">
      <BisToolbar>
        <el-input
          v-model="query.keyword"
          placeholder="用户名"
          clearable
          style="width: 180px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select
          v-model="query.result"
          placeholder="结果"
          clearable
          style="width: 120px"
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
        <template #actions>
          <el-button @click="handleSearch">查询</el-button>
        </template>
      </BisToolbar>
      <BisDataTable
        :data="list"
        :columns="columns"
        :loading="loading"
        :page-no="pageNo"
        :page-size="pageSize"
        :total="total"
        @update:page-no="v => ((pageNo = v), loadData())"
        @update:page-size="v => ((pageSize = v), (pageNo = 1), loadData())"
        @change="loadData"
      >
        <template #createTime="{ row }">{{
          formatTime(row.createTime)
        }}</template>
        <template #result="{ row }">
          <el-tag :type="row.result === 'SUCCESS' ? 'success' : 'danger'">
            {{ row.result === "SUCCESS" ? "成功" : "失败" }}
          </el-tag>
        </template>
      </BisDataTable>
    </el-card>
  </div>
</template>

<style scoped>
.ops-page {
  padding: 16px;
}
</style>
