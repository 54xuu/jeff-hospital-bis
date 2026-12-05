<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { ElMessageBox } from "element-plus";
import dayjs from "dayjs";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import {
  createLabReport,
  getLabReport,
  getLabReportPage,
  submitLabReport,
  updateLabReport,
  type LabItem,
  type LabReportForm,
  type LabReportItem
} from "@/api/modules/lab";
import { getHospitalList, type HospitalItem } from "@/api/modules/hospital";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({ name: "LabReport" });

const canSave = hasPerms("lab:report:save");
const canSubmit = hasPerms("flow:submit");
const statusLabels: Record<string, string> = {
  DRAFT: "草稿",
  PENDING: "审核中",
  APPROVED: "已通过",
  REJECTED: "已驳回"
};

const columns: Array<BisTableColumn> = [
  { prop: "reportNo", label: "报告号", width: 130 },
  { prop: "patientName", label: "患者", width: 110 },
  { prop: "status", label: "状态", width: 100, slot: "status" },
  {
    prop: "conclusion",
    label: "结论",
    minWidth: 200,
    showOverflowTooltip: true
  },
  { prop: "createTime", label: "创建时间", width: 180, slot: "createTime" },
  {
    prop: "operation",
    label: "操作",
    width: 200,
    fixed: "right",
    slot: "operation"
  }
];

const query = reactive<{ hospitalId?: string; keyword: string }>({
  hospitalId: undefined,
  keyword: ""
});
const list = ref<Array<LabReportItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);
const hospitalOptions = ref<Array<HospitalItem>>([]);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const form = reactive<LabReportForm>({
  hospitalId: "",
  applyNo: "",
  patientName: "",
  reportNo: "",
  conclusion: "",
  items: [
    {
      itemName: "",
      resultValue: "",
      unit: "",
      referenceRange: "",
      sortOrder: 1
    }
  ]
});

const detailVisible = ref(false);
const detail = ref<LabReportItem | null>(null);

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

function statusTag(status: string) {
  if (status === "APPROVED") return "success";
  if (status === "REJECTED") return "danger";
  if (status === "PENDING") return "warning";
  return "info";
}

async function loadHospitals() {
  try {
    hospitalOptions.value = await getHospitalList();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function loadData() {
  loading.value = true;
  try {
    const page = await getLabReportPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      hospitalId: query.hospitalId,
      keyword: query.keyword.trim() || undefined
    });
    list.value = page.list;
    total.value = page.total;
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  pageNo.value = 1;
  loadData();
}

function resetForm() {
  form.id = undefined;
  form.hospitalId = query.hospitalId ?? "";
  form.applyNo = "";
  form.patientName = "";
  form.reportNo = "";
  form.conclusion = "";
  form.items = [
    {
      itemName: "",
      resultValue: "",
      unit: "",
      referenceRange: "",
      sortOrder: 1
    }
  ];
}

function handleCreate() {
  resetForm();
  dialogTitle.value = "录入检验报告";
  dialogVisible.value = true;
}

async function handleEdit(row: LabReportItem) {
  try {
    const full = await getLabReport(row.id);
    resetForm();
    form.id = full.id;
    form.hospitalId = full.hospitalId;
    form.applyNo = "";
    form.patientName = full.patientName;
    form.reportNo = full.reportNo;
    form.conclusion = full.conclusion ?? "";
    form.items = full.items.map(item => ({
      itemName: item.itemName,
      resultValue: item.resultValue,
      unit: item.unit,
      referenceRange: item.referenceRange,
      sortOrder: item.sortOrder
    }));
    dialogTitle.value = "修改检验报告";
    dialogVisible.value = true;
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

function addItem() {
  form.items.push({
    itemName: "",
    resultValue: "",
    unit: "",
    referenceRange: "",
    sortOrder: form.items.length + 1
  });
}

function removeItem(index: number) {
  form.items.splice(index, 1);
}

async function handleSave() {
  if (
    !form.hospitalId ||
    !form.applyNo ||
    !form.patientName ||
    !form.reportNo
  ) {
    message("请填写医院、申请单号、患者与报告号", { type: "warning" });
    return;
  }
  if (
    !form.items.length ||
    form.items.some((item: LabItem) => !item.itemName.trim())
  ) {
    message("请至少填写一条检验明细", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    if (form.id) {
      await updateLabReport(form.id, { ...form });
    } else {
      await createLabReport({ ...form });
    }
    dialogVisible.value = false;
    message("报告已保存为草稿", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function handleSubmit(row: LabReportItem) {
  try {
    await ElMessageBox.confirm(
      `提交报告「${row.reportNo}」进入审核？`,
      "提交审核",
      { type: "warning" }
    );
    await submitLabReport(row.id);
    message("已提交审核", { type: "success" });
    await loadData();
  } catch (error) {
    if (error !== "cancel") message(errorText(error), { type: "error" });
  }
}

async function handleDetail(row: LabReportItem) {
  try {
    detail.value = await getLabReport(row.id);
    detailVisible.value = true;
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

onMounted(async () => {
  await loadHospitals();
  await loadData();
});
</script>

<template>
  <div class="lab-page">
    <BisPageHeader
      title="检验报告"
      description="示例模块：录入报告后提交审核，审核在「流程中心」完成；本模块可整体删除。"
    />
    <el-card shadow="never">
      <BisToolbar>
        <el-select
          v-model="query.hospitalId"
          placeholder="所属医院"
          clearable
          style="width: 200px"
          @change="handleSearch"
        >
          <el-option
            v-for="item in hospitalOptions"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-input
          v-model="query.keyword"
          placeholder="报告号 / 患者"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <template #actions>
          <el-button @click="handleSearch">查询</el-button>
          <el-button v-if="canSave" type="primary" @click="handleCreate"
            >录入报告</el-button
          >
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
        <template #status="{ row }">
          <el-tag :type="statusTag(row.status)">{{
            statusLabels[row.status] || row.status
          }}</el-tag>
        </template>
        <template #createTime="{ row }">{{
          formatTime(row.createTime)
        }}</template>
        <template #operation="{ row }">
          <el-button
            link
            type="primary"
            @click="handleDetail(row as LabReportItem)"
            >查看</el-button
          >
          <el-button
            v-if="
              canSave && (row.status === 'DRAFT' || row.status === 'REJECTED')
            "
            link
            type="primary"
            @click="handleEdit(row as LabReportItem)"
          >
            修改
          </el-button>
          <el-button
            v-if="
              canSubmit && (row.status === 'DRAFT' || row.status === 'REJECTED')
            "
            link
            type="success"
            @click="handleSubmit(row as LabReportItem)"
          >
            提交审核
          </el-button>
        </template>
      </BisDataTable>
    </el-card>

    <BisFormDialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="760px"
      :model="form"
      :loading="saving"
      @confirm="handleSave"
    >
      <el-form-item label="所属医院">
        <el-select
          v-model="form.hospitalId"
          placeholder="请选择医院"
          :disabled="!!form.id"
          style="width: 100%"
        >
          <el-option
            v-for="item in hospitalOptions"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="申请单号">
        <el-input
          v-model="form.applyNo"
          placeholder="不存在时自动创建申请单"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="患者姓名">
        <el-input v-model="form.patientName" maxlength="64" />
      </el-form-item>
      <el-form-item label="报告号">
        <el-input v-model="form.reportNo" maxlength="32" />
      </el-form-item>
      <el-form-item label="结论">
        <el-input
          v-model="form.conclusion"
          type="textarea"
          :rows="2"
          maxlength="1000"
        />
      </el-form-item>
      <el-divider content-position="left">检验明细</el-divider>
      <div v-for="(item, index) in form.items" :key="index" class="item-row">
        <el-input
          v-model="item.itemName"
          placeholder="项目名称"
          style="width: 150px"
        />
        <el-input
          v-model="item.resultValue"
          placeholder="结果"
          style="width: 110px"
        />
        <el-input v-model="item.unit" placeholder="单位" style="width: 100px" />
        <el-input
          v-model="item.referenceRange"
          placeholder="参考范围"
          style="width: 130px"
        />
        <el-button
          link
          type="danger"
          :disabled="form.items.length === 1"
          @click="removeItem(index)"
          >删除</el-button
        >
      </div>
      <el-button @click="addItem">添加明细</el-button>
    </BisFormDialog>

    <el-dialog v-model="detailVisible" title="检验报告" width="680px">
      <template v-if="detail">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="报告号">{{
            detail.reportNo
          }}</el-descriptions-item>
          <el-descriptions-item label="患者">{{
            detail.patientName
          }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTag(detail.status)">{{
              statusLabels[detail.status] || detail.status
            }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="结论">{{
            detail.conclusion || "—"
          }}</el-descriptions-item>
        </el-descriptions>
        <el-table :data="detail.items" border size="small" class="mt-3">
          <el-table-column prop="itemName" label="项目" />
          <el-table-column prop="resultValue" label="结果" width="110" />
          <el-table-column prop="unit" label="单位" width="100" />
          <el-table-column prop="referenceRange" label="参考范围" width="140" />
        </el-table>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.lab-page {
  padding: 16px;
}

.item-row {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}

.mt-3 {
  margin-top: 12px;
}
</style>
