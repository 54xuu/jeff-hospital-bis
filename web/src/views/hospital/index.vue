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
  createHospital,
  deleteHospital,
  getHospitalPage,
  updateHospital,
  updateHospitalStatus,
  type HospitalForm,
  type HospitalItem
} from "@/api/modules/hospital";
import type { EnableStatus } from "@/api/http";
import { hasPerms, isSuperAdmin } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "HospitalIndex"
});

// 医院是全系统顶层维度，新增、编辑、启停、删除仅超级管理员可执行
const canSave = isSuperAdmin() && hasPerms("hospital:save");
const canDelete = isSuperAdmin() && hasPerms("hospital:delete");

const columns: Array<BisTableColumn> = [
  { prop: "code", label: "医院编码", width: 120 },
  { prop: "name", label: "医院名称", minWidth: 180, showOverflowTooltip: true },
  { prop: "level", label: "等级", width: 100, slot: "level" },
  { prop: "nature", label: "性质", width: 100, slot: "nature" },
  {
    prop: "address",
    label: "地址",
    minWidth: 200,
    showOverflowTooltip: true
  },
  { prop: "phone", label: "联系电话", width: 130 },
  { prop: "bedCount", label: "床位数", width: 90, align: "right" },
  { prop: "sortOrder", label: "排序", width: 80, align: "right" },
  { prop: "status", label: "状态", width: 90, slot: "status" },
  { prop: "remark", label: "备注", minWidth: 160, showOverflowTooltip: true },
  { label: "操作", width: 200, slot: "actions", fixed: "right" }
];

const query = reactive<{ keyword: string; status?: EnableStatus }>({
  keyword: "",
  status: undefined
});
const list = ref<Array<HospitalItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const dialogRef = ref<InstanceType<typeof BisFormDialog>>();
const form = reactive<HospitalForm>({
  code: "",
  name: "",
  level: "",
  nature: "",
  address: "",
  phone: "",
  bedCount: undefined,
  sortOrder: 0,
  status: 1,
  remark: ""
});

const rules: FormRules = {
  code: [
    { required: true, message: "请输入医院编码", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: "医院编码只能包含字母、数字、下划线与中划线，长度 2~32",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "请输入医院名称", trigger: "blur" }]
};

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

async function loadData() {
  loading.value = true;
  try {
    const result = await getHospitalPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      keyword: query.keyword.trim() || undefined,
      status: query.status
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

function resetForm() {
  form.id = undefined;
  form.code = "";
  form.name = "";
  form.level = "";
  form.nature = "";
  form.address = "";
  form.phone = "";
  form.bedCount = undefined;
  form.sortOrder = 0;
  form.status = 1;
  form.remark = "";
}

function handleCreate() {
  resetForm();
  dialogTitle.value = "新增医院";
  dialogVisible.value = true;
}

function handleEdit(row: HospitalItem) {
  resetForm();
  form.id = row.id;
  form.code = row.code;
  form.name = row.name;
  form.level = row.level ?? "";
  form.nature = row.nature ?? "";
  form.address = row.address ?? "";
  form.phone = row.phone ?? "";
  form.bedCount = row.bedCount;
  form.sortOrder = row.sortOrder ?? 0;
  form.status = row.status;
  form.remark = row.remark ?? "";
  dialogTitle.value = "编辑医院";
  dialogVisible.value = true;
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    if (form.id) {
      await updateHospital(form.id, { ...form });
      message("医院已更新", { type: "success" });
    } else {
      await createHospital({ ...form });
      message("医院已新增", { type: "success" });
    }
    dialogVisible.value = false;
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function handleToggleStatus(row: HospitalItem) {
  const next: EnableStatus = row.status === 1 ? 0 : 1;
  try {
    await updateHospitalStatus(row.id, next);
    message(next === 1 ? "已启用" : "已停用", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleDelete(row: HospitalItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除医院「${row.name}」？删除后不可恢复。`,
      "删除确认",
      {
        type: "warning",
        confirmButtonText: "确认删除",
        cancelButtonText: "取消"
      }
    );
  } catch {
    return;
  }
  try {
    await deleteHospital(row.id);
    message("医院已删除", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

onMounted(() => {
  void loadData();
});
</script>

<template>
  <div class="page">
    <BisPageHeader title="医院管理" description="医院主数据，全系统顶层维度" />
    <el-card class="page-card">
      <BisToolbar
        :show-create="canSave"
        @search="handleSearch"
        @create="handleCreate"
      >
        <el-input
          v-model="query.keyword"
          placeholder="医院编码 / 名称"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="query.status"
          placeholder="状态"
          clearable
          @change="handleSearch"
        >
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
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
        <template #status="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? "启用" : "停用" }}
          </el-tag>
        </template>
        <template #actions="{ row }">
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="handleEdit(row as HospitalItem)"
          >
            编辑
          </el-button>
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="handleToggleStatus(row as HospitalItem)"
          >
            {{ row.status === 1 ? "停用" : "启用" }}
          </el-button>
          <el-button
            v-if="canDelete"
            link
            type="danger"
            @click="handleDelete(row as HospitalItem)"
          >
            删除
          </el-button>
        </template>
      </BisDataTable>
    </el-card>

    <BisFormDialog
      ref="dialogRef"
      v-model="dialogVisible"
      :title="dialogTitle"
      :model="form"
      :rules="rules"
      :loading="saving"
      @confirm="handleSave"
    >
      <el-form-item label="医院编码" prop="code">
        <el-input v-model="form.code" placeholder="如 H001" maxlength="32" />
      </el-form-item>
      <el-form-item label="医院名称" prop="name">
        <el-input
          v-model="form.name"
          placeholder="请输入医院名称"
          maxlength="128"
        />
      </el-form-item>
      <el-form-item label="等级" prop="level">
        <BisDictSelect
          v-model="form.level"
          type-code="hospital_level"
          placeholder="请选择医院等级"
        />
      </el-form-item>
      <el-form-item label="性质" prop="nature">
        <BisDictSelect
          v-model="form.nature"
          type-code="hospital_nature"
          placeholder="请选择医院性质"
        />
      </el-form-item>
      <el-form-item label="地址" prop="address">
        <el-input
          v-model="form.address"
          placeholder="请输入地址"
          maxlength="255"
        />
      </el-form-item>
      <el-form-item label="联系电话" prop="phone">
        <el-input
          v-model="form.phone"
          placeholder="请输入联系电话"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="床位数" prop="bedCount">
        <el-input-number v-model="form.bedCount" :min="0" :max="999999" />
      </el-form-item>
      <el-form-item label="排序" prop="sortOrder">
        <el-input-number v-model="form.sortOrder" :min="0" :max="999999" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-radio-group v-model="form.status">
          <el-radio :value="1">启用</el-radio>
          <el-radio :value="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input
          v-model="form.remark"
          type="textarea"
          :rows="2"
          maxlength="255"
          show-word-limit
        />
      </el-form-item>
    </BisFormDialog>
  </div>
</template>
