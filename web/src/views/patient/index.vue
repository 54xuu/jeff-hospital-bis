<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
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
  createPatient,
  deletePatient,
  getPatientDetail,
  getPatientPage,
  updatePatient,
  type PatientForm,
  type PatientItem
} from "@/api/modules/patient";
import { getHospitalList, type HospitalItem } from "@/api/modules/hospital";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "PatientIndex"
});

const canSave = hasPerms("patient:save");
const canDelete = hasPerms("patient:delete");
/** 无 `patient:detail` 时列表只有脱敏值，不能用于编辑，也看不到完整值 */
const canDetail = hasPerms("patient:detail");

const columns: Array<BisTableColumn> = [
  {
    prop: "hospitalId",
    label: "所属医院",
    minWidth: 140,
    slot: "hospital",
    showOverflowTooltip: true
  },
  { prop: "patientNo", label: "患者编号", width: 110 },
  { prop: "name", label: "姓名", width: 90 },
  { prop: "gender", label: "性别", width: 60, slot: "gender" },
  { prop: "age", label: "年龄", width: 70 },
  { prop: "birthday", label: "出生日期", width: 105 },
  { prop: "idType", label: "证件类型", width: 100, slot: "idType" },
  { prop: "idNo", label: "证件号", minWidth: 150, showOverflowTooltip: true },
  { prop: "phone", label: "手机号", width: 120 },
  { prop: "address", label: "地址", minWidth: 150, showOverflowTooltip: true },
  {
    prop: "insuranceNo",
    label: "医保号",
    minWidth: 120,
    showOverflowTooltip: true
  },
  // 状态与操作一起固定在右侧：列总宽超过 1440 视口可用宽度时横向滚动，二者始终可见
  { prop: "status", label: "状态", width: 80, slot: "status", fixed: "right" },
  { label: "操作", width: 180, slot: "actions", fixed: "right" }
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
const list = ref<Array<PatientItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);
const hospitalOptions = ref<Array<HospitalItem>>([]);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const dialogRef = ref<InstanceType<typeof BisFormDialog>>();
const form = reactive<PatientForm>({
  hospitalId: "",
  patientNo: "",
  name: "",
  gender: undefined,
  birthday: undefined,
  idType: undefined,
  idNo: "",
  phone: "",
  address: "",
  insuranceNo: "",
  ethnicity: undefined,
  maritalStatus: undefined,
  occupation: undefined,
  workUnit: "",
  bloodType: undefined,
  contactName: "",
  contactPhone: "",
  contactRelation: "",
  status: 1,
  remark: ""
});

const detailVisible = ref(false);
const detailLoading = ref(false);
const detail = ref<PatientItem>();

const rules: FormRules = {
  hospitalId: [
    { required: true, message: "请选择所属医院", trigger: "change" }
  ],
  patientNo: [
    { required: true, message: "请输入患者编号", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: "患者编号只能包含字母、数字、下划线与中划线，长度 2~32",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "请输入患者姓名", trigger: "blur" }]
};

const hospitalNameMap = computed(() => {
  const map = new Map<string, string>();
  hospitalOptions.value.forEach(item => map.set(item.id, item.name));
  return map;
});

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function hospitalName(hospitalId?: string) {
  if (!hospitalId) return "—";
  return hospitalNameMap.value.get(hospitalId) ?? hospitalId;
}

async function loadHospitals() {
  // 医院下拉需要 `hospital:list`，无权限时不请求，避免页面加载即报错
  if (!hasPerms("hospital:list")) return;
  try {
    hospitalOptions.value = await getHospitalList();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function loadData() {
  loading.value = true;
  try {
    const result = await getPatientPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      hospitalId: query.hospitalId,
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
  form.hospitalId = query.hospitalId ?? "";
  form.patientNo = "";
  form.name = "";
  form.gender = undefined;
  form.birthday = undefined;
  form.idType = undefined;
  form.idNo = "";
  form.phone = "";
  form.address = "";
  form.insuranceNo = "";
  form.ethnicity = undefined;
  form.maritalStatus = undefined;
  form.occupation = undefined;
  form.workUnit = "";
  form.bloodType = undefined;
  form.contactName = "";
  form.contactPhone = "";
  form.contactRelation = "";
  form.status = 1;
  form.remark = "";
}

function handleCreate() {
  resetForm();
  dialogTitle.value = "新增患者";
  dialogVisible.value = true;
}

/** 编辑必须先取详情：列表与保存响应中的敏感字段可能是脱敏值，直接回填会把掩码写回数据库 */
async function handleEdit(row: PatientItem) {
  let full: PatientItem;
  try {
    full = await getPatientDetail(row.id);
  } catch (error) {
    message(errorText(error), { type: "error" });
    return;
  }
  resetForm();
  form.id = full.id;
  form.hospitalId = full.hospitalId;
  form.patientNo = full.patientNo;
  form.name = full.name;
  form.gender = full.gender;
  form.birthday = full.birthday;
  form.idType = full.idType;
  form.idNo = full.idNo ?? "";
  form.phone = full.phone ?? "";
  form.address = full.address ?? "";
  form.insuranceNo = full.insuranceNo ?? "";
  form.ethnicity = full.ethnicity;
  form.maritalStatus = full.maritalStatus;
  form.occupation = full.occupation;
  form.workUnit = full.workUnit ?? "";
  form.bloodType = full.bloodType;
  form.contactName = full.contactName ?? "";
  form.contactPhone = full.contactPhone ?? "";
  form.contactRelation = full.contactRelation ?? "";
  form.status = full.status;
  form.remark = full.remark ?? "";
  dialogTitle.value = "编辑患者";
  dialogVisible.value = true;
}

async function handleDetail(row: PatientItem) {
  detailVisible.value = true;
  detailLoading.value = true;
  detail.value = undefined;
  try {
    detail.value = await getPatientDetail(row.id);
  } catch (error) {
    message(errorText(error), { type: "error" });
    detailVisible.value = false;
  } finally {
    detailLoading.value = false;
  }
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    if (form.id) {
      await updatePatient(form.id, { ...form });
      message("患者已更新", { type: "success" });
    } else {
      await createPatient({ ...form });
      message("患者已新增", { type: "success" });
    }
    dialogVisible.value = false;
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function handleDelete(row: PatientItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除患者「${row.name}（${row.patientNo}）」？删除后不可恢复。`,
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
    await deletePatient(row.id);
    message("患者已删除", { type: "success" });
    await loadData();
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
  <div class="page">
    <BisPageHeader
      title="患者管理"
      description="患者主数据，证件号、手机号与地址在列表中脱敏展示"
    />
    <el-card class="page-card">
      <BisToolbar
        :show-create="canSave"
        @search="handleSearch"
        @create="handleCreate"
      >
        <el-select
          v-model="query.hospitalId"
          placeholder="所属医院"
          clearable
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
          placeholder="姓名 / 编号 / 证件号 / 手机号"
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
        <template #hospital="{ row }">
          {{ hospitalName(row.hospitalId) }}
        </template>
        <template #gender="{ row }">
          <BisDictTag type-code="gender" :value="row.gender" />
        </template>
        <template #idType="{ row }">
          <BisDictTag type-code="id_type" :value="row.idType" />
        </template>
        <template #status="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? "启用" : "停用" }}
          </el-tag>
        </template>
        <template #actions="{ row }">
          <el-button
            v-if="canDetail"
            link
            type="primary"
            @click="handleDetail(row as PatientItem)"
          >
            详情
          </el-button>
          <el-button
            v-if="canSave && canDetail"
            link
            type="primary"
            @click="handleEdit(row as PatientItem)"
          >
            编辑
          </el-button>
          <el-button
            v-if="canDelete"
            link
            type="danger"
            @click="handleDelete(row as PatientItem)"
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
      <el-form-item label="患者编号" prop="patientNo">
        <el-input
          v-model="form.patientNo"
          placeholder="如 P0001"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="姓名" prop="name">
        <el-input
          v-model="form.name"
          placeholder="请输入患者姓名"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="性别" prop="gender">
        <BisDictSelect
          v-model="form.gender"
          type-code="gender"
          placeholder="请选择性别"
        />
      </el-form-item>
      <el-form-item label="出生日期" prop="birthday">
        <el-date-picker
          v-model="form.birthday"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="请选择出生日期"
        />
      </el-form-item>
      <el-form-item label="证件类型" prop="idType">
        <BisDictSelect
          v-model="form.idType"
          type-code="id_type"
          placeholder="请选择证件类型"
        />
      </el-form-item>
      <el-form-item label="证件号" prop="idNo">
        <el-input
          v-model="form.idNo"
          placeholder="请输入证件号"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="手机号" prop="phone">
        <el-input
          v-model="form.phone"
          placeholder="请输入手机号"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="地址" prop="address">
        <el-input
          v-model="form.address"
          placeholder="请输入地址"
          maxlength="255"
        />
      </el-form-item>
      <el-form-item label="医保号" prop="insuranceNo">
        <el-input
          v-model="form.insuranceNo"
          placeholder="请输入医保号"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="民族" prop="ethnicity">
        <BisDictSelect
          v-model="form.ethnicity"
          type-code="ethnicity"
          placeholder="请选择民族"
        />
      </el-form-item>
      <el-form-item label="婚姻状况" prop="maritalStatus">
        <BisDictSelect
          v-model="form.maritalStatus"
          type-code="marital_status"
          placeholder="请选择婚姻状况"
        />
      </el-form-item>
      <el-form-item label="职业" prop="occupation">
        <BisDictSelect
          v-model="form.occupation"
          type-code="occupation"
          placeholder="请选择职业"
        />
      </el-form-item>
      <el-form-item label="工作单位" prop="workUnit">
        <el-input
          v-model="form.workUnit"
          placeholder="请输入工作单位"
          maxlength="255"
        />
      </el-form-item>
      <el-form-item label="血型" prop="bloodType">
        <BisDictSelect
          v-model="form.bloodType"
          type-code="blood_type"
          placeholder="请选择血型"
        />
      </el-form-item>
      <el-form-item label="联系人" prop="contactName">
        <el-input
          v-model="form.contactName"
          placeholder="请输入联系人姓名"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="联系人电话" prop="contactPhone">
        <el-input
          v-model="form.contactPhone"
          placeholder="请输入联系人手机号"
          maxlength="11"
        />
      </el-form-item>
      <el-form-item label="与患者关系" prop="contactRelation">
        <el-input
          v-model="form.contactRelation"
          placeholder="如 配偶、子女"
          maxlength="32"
        />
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

    <el-dialog
      v-model="detailVisible"
      title="患者详情"
      width="640px"
      destroy-on-close
    >
      <div v-loading="detailLoading">
        <el-descriptions v-if="detail" :column="1" border>
          <el-descriptions-item label="所属医院">
            {{ hospitalName(detail.hospitalId) }}
          </el-descriptions-item>
          <el-descriptions-item label="患者编号">
            {{ detail.patientNo }}
          </el-descriptions-item>
          <el-descriptions-item label="姓名">
            {{ detail.name }}
          </el-descriptions-item>
          <el-descriptions-item label="性别">
            <BisDictTag type-code="gender" :value="detail.gender" />
          </el-descriptions-item>
          <el-descriptions-item label="出生日期">
            {{ detail.birthday || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="年龄">
            {{ detail.age ?? "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="证件类型">
            <BisDictTag type-code="id_type" :value="detail.idType" />
          </el-descriptions-item>
          <el-descriptions-item label="证件号">
            {{ detail.idNo || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="手机号">
            {{ detail.phone || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="地址">
            {{ detail.address || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="医保号">
            {{ detail.insuranceNo || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="民族">
            <BisDictTag type-code="ethnicity" :value="detail.ethnicity" />
          </el-descriptions-item>
          <el-descriptions-item label="婚姻状况">
            <BisDictTag
              type-code="marital_status"
              :value="detail.maritalStatus"
            />
          </el-descriptions-item>
          <el-descriptions-item label="职业">
            <BisDictTag type-code="occupation" :value="detail.occupation" />
          </el-descriptions-item>
          <el-descriptions-item label="工作单位">
            {{ detail.workUnit || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="血型">
            <BisDictTag type-code="blood_type" :value="detail.bloodType" />
          </el-descriptions-item>
          <el-descriptions-item label="联系人">
            {{ detail.contactName || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="联系人电话">
            {{ detail.contactPhone || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="与患者关系">
            {{ detail.contactRelation || "—" }}
          </el-descriptions-item>
          <el-descriptions-item label="状态">
            {{ detail.status === 1 ? "启用" : "停用" }}
          </el-descriptions-item>
          <el-descriptions-item label="备注">
            {{ detail.remark || "—" }}
          </el-descriptions-item>
        </el-descriptions>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>
