<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { ElMessageBox, type FormRules } from "element-plus";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import BisDictSelect from "@/components/BisDictSelect/index.vue";
import BisDictTag from "@/components/BisDictTag/index.vue";
import {
  createStaff,
  deleteStaff,
  getStaffPage,
  updateStaff,
  updateStaffStatus,
  type StaffForm,
  type StaffItem
} from "@/api/modules/staff";
import { getHospitalList, type HospitalItem } from "@/api/modules/hospital";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "Staff"
});

const canSave = hasPerms("staff:save");
const canDelete = hasPerms("staff:delete");

const columns: Array<BisTableColumn> = [
  {
    prop: "hospitalId",
    label: "所属医院",
    minWidth: 140,
    slot: "hospital",
    showOverflowTooltip: true
  },
  { prop: "staffNo", label: "工号", width: 110 },
  { prop: "name", label: "姓名", width: 100 },
  { prop: "pinyinCode", label: "拼音码", width: 90 },
  { prop: "gender", label: "性别", width: 70, slot: "gender" },
  { prop: "title", label: "职称", width: 110, showOverflowTooltip: true },
  { prop: "position", label: "职务", width: 110, showOverflowTooltip: true },
  { prop: "jobCategory", label: "岗位类别", width: 100 },
  { prop: "phone", label: "联系电话", width: 130 },
  { prop: "status", label: "状态", width: 80, slot: "status" },
  {
    prop: "operation",
    label: "操作",
    width: 170,
    fixed: "right",
    slot: "operation"
  }
];

const query = reactive<{
  hospitalId?: string;
  keyword: string;
  status?: EnableStatus;
}>({
  hospitalId: undefined,
  keyword: "",
  status: undefined
});
const list = ref<Array<StaffItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);
const hospitalOptions = ref<Array<HospitalItem>>([]);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const formRef = ref();
const form = reactive<StaffForm>({
  hospitalId: "",
  staffNo: "",
  name: "",
  gender: undefined,
  deptId: undefined,
  title: "",
  position: "",
  jobCategory: "",
  qualification: "",
  phone: "",
  status: 1,
  remark: ""
});

const rules: FormRules = {
  hospitalId: [
    { required: true, message: "请选择所属医院", trigger: "change" }
  ],
  staffNo: [
    { required: true, message: "请输入工号", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: "工号只能包含字母、数字、下划线与中划线，长度 2~32",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "请输入姓名", trigger: "blur" }]
};

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function hospitalName(id?: string) {
  return hospitalOptions.value.find(item => item.id === id)?.name ?? "—";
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
    const page = await getStaffPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      hospitalId: query.hospitalId,
      keyword: query.keyword.trim() || undefined,
      status: query.status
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
  form.staffNo = "";
  form.name = "";
  form.gender = undefined;
  form.deptId = undefined;
  form.title = "";
  form.position = "";
  form.jobCategory = "";
  form.qualification = "";
  form.phone = "";
  form.status = 1;
  form.remark = "";
}

function handleCreate() {
  resetForm();
  dialogTitle.value = "新增员工";
  dialogVisible.value = true;
}

function handleEdit(row: StaffItem) {
  resetForm();
  Object.assign(form, {
    id: row.id,
    hospitalId: row.hospitalId,
    staffNo: row.staffNo,
    name: row.name,
    gender: row.gender,
    deptId: row.deptId,
    title: row.title ?? "",
    position: row.position ?? "",
    jobCategory: row.jobCategory ?? "",
    qualification: row.qualification ?? "",
    phone: row.phone ?? "",
    status: row.status,
    remark: row.remark ?? ""
  });
  dialogTitle.value = "编辑员工";
  dialogVisible.value = true;
}

async function handleSave() {
  await formRef.value?.validate();
  saving.value = true;
  try {
    const payload: StaffForm = { ...form, hospitalId: form.hospitalId };
    if (form.id) {
      await updateStaff(form.id, payload);
    } else {
      await createStaff(payload);
    }
    dialogVisible.value = false;
    message("员工已保存", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function toggleStatus(row: StaffItem) {
  const next = row.status === 1 ? 0 : 1;
  try {
    await updateStaffStatus(row.id, next as EnableStatus);
    message(next === 1 ? "已设为在职" : "已设为离职", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleDelete(row: StaffItem) {
  try {
    await ElMessageBox.confirm(`确定删除员工「${row.name}」吗？`, "删除确认", {
      type: "warning"
    });
    await deleteStaff(row.id);
    message("员工已删除", { type: "success" });
    await loadData();
  } catch (error) {
    if (error !== "cancel") message(errorText(error), { type: "error" });
  }
}

onMounted(async () => {
  await loadHospitals();
  await loadData();
});
</script>

<template>
  <div class="staff-page">
    <BisPageHeader
      title="员工管理"
      description="维护院内职工档案；工号在同一医院内唯一，支持拼音码检索。"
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
          placeholder="工号 / 姓名 / 拼音码"
          clearable
          style="width: 220px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select
          v-model="query.status"
          placeholder="状态"
          clearable
          style="width: 120px"
          @change="handleSearch"
        >
          <el-option label="在职" :value="1" />
          <el-option label="离职" :value="0" />
        </el-select>
        <template #actions>
          <el-button @click="handleSearch">查询</el-button>
          <el-button v-if="canSave" type="primary" @click="handleCreate"
            >新增员工</el-button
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
        <template #hospital="{ row }">
          {{ hospitalName(row.hospitalId) }}
        </template>
        <template #gender="{ row }">
          <BisDictTag type-code="gender" :value="row.gender" />
        </template>
        <template #status="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? "在职" : "离职" }}
          </el-tag>
        </template>
        <template #operation="{ row }">
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="handleEdit(row as StaffItem)"
            >编辑</el-button
          >
          <el-button
            v-if="canSave"
            link
            type="warning"
            @click="toggleStatus(row as StaffItem)"
          >
            {{ row.status === 1 ? "离职" : "复职" }}
          </el-button>
          <el-button
            v-if="canDelete"
            link
            type="danger"
            @click="handleDelete(row as StaffItem)"
            >删除</el-button
          >
        </template>
      </BisDataTable>
    </el-card>

    <BisFormDialog
      ref="formRef"
      v-model="dialogVisible"
      :title="dialogTitle"
      width="640px"
      :model="form"
      :rules="rules"
      :loading="saving"
      @confirm="handleSave"
    >
      <el-form-item label="所属医院" prop="hospitalId">
        <el-select
          v-model="form.hospitalId"
          placeholder="请选择所属医院"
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
      <el-form-item label="工号" prop="staffNo">
        <el-input
          v-model="form.staffNo"
          placeholder="如 S0001"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="姓名" prop="name">
        <el-input v-model="form.name" placeholder="请输入姓名" maxlength="64" />
      </el-form-item>
      <el-form-item label="性别" prop="gender">
        <BisDictSelect
          v-model="form.gender"
          type-code="gender"
          placeholder="请选择性别"
        />
      </el-form-item>
      <el-form-item label="职称" prop="title">
        <el-input
          v-model="form.title"
          placeholder="如 主任医师"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="职务" prop="position">
        <el-input
          v-model="form.position"
          placeholder="如 科主任"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="岗位类别" prop="jobCategory">
        <el-input
          v-model="form.jobCategory"
          placeholder="如 医生、护士、医技、行政"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="资质" prop="qualification">
        <el-input
          v-model="form.qualification"
          type="textarea"
          :rows="2"
          maxlength="255"
        />
      </el-form-item>
      <el-form-item label="联系电话" prop="phone">
        <el-input v-model="form.phone" maxlength="32" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">在职</el-radio>
          <el-radio :value="0">离职</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input
          v-model="form.remark"
          type="textarea"
          :rows="2"
          maxlength="255"
        />
      </el-form-item>
      <el-form-item label="所属科室" prop="deptId">
        <el-input
          v-model="form.deptId"
          placeholder="可留空，后续在科室管理中维护"
          maxlength="32"
        />
      </el-form-item>
    </BisFormDialog>
  </div>
</template>

<style scoped>
.staff-page {
  padding: 16px;
}
</style>
