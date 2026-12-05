<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { ElMessageBox, type FormRules } from "element-plus";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import {
  createDept,
  deleteDept,
  getDeptTree,
  updateDept,
  updateDeptStatus,
  type DeptForm,
  type DeptItem,
  type DeptType
} from "@/api/modules/dept";
import { getHospitalList, type HospitalItem } from "@/api/modules/hospital";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "DeptIndex"
});

const canSave = hasPerms("dept:save");
const canDelete = hasPerms("dept:delete");

const typeOptions: Array<{ label: string; value: DeptType }> = [
  { label: "临床", value: "clinical" },
  { label: "医技", value: "medical" },
  { label: "行政", value: "admin" },
  { label: "其他", value: "other" }
];

const columns: Array<BisTableColumn> = [
  { prop: "name", label: "科室名称", minWidth: 180, showOverflowTooltip: true },
  { prop: "code", label: "科室编码", width: 120 },
  {
    prop: "hospitalId",
    label: "所属医院",
    minWidth: 140,
    slot: "hospital",
    showOverflowTooltip: true
  },
  { prop: "type", label: "类型", width: 80, slot: "type" },
  { prop: "parentId", label: "上级科室", minWidth: 120, slot: "parent" },
  { prop: "leader", label: "负责人", width: 100 },
  { prop: "sortOrder", label: "排序", width: 70, align: "right" },
  { prop: "remark", label: "备注", minWidth: 140, showOverflowTooltip: true },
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
const tree = ref<Array<DeptItem>>([]);
const loading = ref(false);
const hospitalOptions = ref<Array<HospitalItem>>([]);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const dialogRef = ref<InstanceType<typeof BisFormDialog>>();
const parentTree = ref<Array<DeptItem>>([]);
const form = reactive<DeptForm>({
  hospitalId: "",
  code: "",
  name: "",
  type: undefined,
  parentId: undefined,
  leader: "",
  sortOrder: 0,
  status: 1,
  remark: ""
});

const rules: FormRules = {
  hospitalId: [
    { required: true, message: "请选择所属医院", trigger: "change" }
  ],
  code: [
    { required: true, message: "请输入科室编码", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: "科室编码只能包含字母、数字、下划线与中划线，长度 2~32",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "请输入科室名称", trigger: "blur" }]
};

const hospitalNameMap = computed(() => {
  const map = new Map<string, string>();
  hospitalOptions.value.forEach(item => map.set(item.id, item.name));
  return map;
});

const deptNameMap = computed(() => {
  const map = new Map<string, string>();
  const walk = (nodes: Array<DeptItem>) => {
    nodes.forEach(node => {
      map.set(node.id, node.name);
      if (node.children?.length) walk(node.children);
    });
  };
  walk(tree.value);
  return map;
});

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function typeLabel(type?: string) {
  return typeOptions.find(item => item.value === type)?.label ?? "—";
}

function hospitalName(hospitalId?: string) {
  if (!hospitalId) return "—";
  return hospitalNameMap.value.get(hospitalId) ?? hospitalId;
}

function parentName(parentId?: string) {
  if (!parentId) return "—";
  return deptNameMap.value.get(parentId) ?? "—";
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
    tree.value = await getDeptTree({
      hospitalId: query.hospitalId,
      keyword: query.keyword.trim() || undefined,
      status: query.status
    });
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    loading.value = false;
  }
}

function handleSearch() {
  void loadData();
}

async function loadParentTree(hospitalId?: string) {
  if (!hospitalId) {
    parentTree.value = [];
    return;
  }
  try {
    parentTree.value = await getDeptTree({ hospitalId });
  } catch (error) {
    message(errorText(error), { type: "error" });
    parentTree.value = [];
  }
}

function resetForm() {
  form.id = undefined;
  form.hospitalId = query.hospitalId ?? "";
  form.code = "";
  form.name = "";
  form.type = undefined;
  form.parentId = undefined;
  form.leader = "";
  form.sortOrder = 0;
  form.status = 1;
  form.remark = "";
}

async function handleCreate() {
  resetForm();
  dialogTitle.value = "新增科室";
  dialogVisible.value = true;
  await loadParentTree(form.hospitalId);
}

async function handleEdit(row: DeptItem) {
  resetForm();
  form.id = row.id;
  form.hospitalId = row.hospitalId;
  form.code = row.code;
  form.name = row.name;
  form.type = row.type;
  form.parentId = row.parentId;
  form.leader = row.leader ?? "";
  form.sortOrder = row.sortOrder ?? 0;
  form.status = row.status;
  form.remark = row.remark ?? "";
  dialogTitle.value = "编辑科室";
  dialogVisible.value = true;
  await loadParentTree(row.hospitalId);
}

async function handleHospitalChange(hospitalId?: string) {
  form.parentId = undefined;
  await loadParentTree(hospitalId);
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    if (form.id) {
      await updateDept(form.id, { ...form });
      message("科室已更新", { type: "success" });
    } else {
      await createDept({ ...form });
      message("科室已新增", { type: "success" });
    }
    dialogVisible.value = false;
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function handleToggleStatus(row: DeptItem) {
  const next: EnableStatus = row.status === 1 ? 0 : 1;
  try {
    await updateDeptStatus(row.id, next);
    message(next === 1 ? "已启用" : "已停用", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleDelete(row: DeptItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除科室「${row.name}」？其下级科室将自动提升为顶级科室。`,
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
    await deleteDept(row.id);
    message("科室已删除", { type: "success" });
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
      title="科室管理"
      description="科室主数据，按医院维护科室树"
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
          placeholder="科室编码 / 名称"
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
        :data="tree"
        :columns="columns"
        :loading="loading"
        :tree-props="{ children: 'children' }"
        default-expand-all
        :show-pagination="false"
      >
        <template #hospital="{ row }">
          {{ hospitalName(row.hospitalId) }}
        </template>
        <template #type="{ row }">
          {{ typeLabel(row.type) }}
        </template>
        <template #parent="{ row }">
          {{ parentName(row.parentId) }}
        </template>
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
            @click="handleEdit(row as DeptItem)"
          >
            编辑
          </el-button>
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="handleToggleStatus(row as DeptItem)"
          >
            {{ row.status === 1 ? "停用" : "启用" }}
          </el-button>
          <el-button
            v-if="canDelete"
            link
            type="danger"
            @click="handleDelete(row as DeptItem)"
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
      <el-form-item label="所属医院" prop="hospitalId">
        <el-select
          v-model="form.hospitalId"
          placeholder="请选择所属医院"
          :disabled="!!form.id"
          style="width: 100%"
          @change="handleHospitalChange"
        >
          <el-option
            v-for="item in hospitalOptions"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="科室编码" prop="code">
        <el-input v-model="form.code" placeholder="如 D001" maxlength="32" />
      </el-form-item>
      <el-form-item label="科室名称" prop="name">
        <el-input
          v-model="form.name"
          placeholder="请输入科室名称"
          maxlength="128"
        />
      </el-form-item>
      <el-form-item label="科室类型" prop="type">
        <el-select v-model="form.type" placeholder="请选择科室类型" clearable>
          <el-option
            v-for="item in typeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="上级科室" prop="parentId">
        <el-tree-select
          v-model="form.parentId"
          :data="parentTree"
          node-key="id"
          :props="{ label: 'name', children: 'children' }"
          check-strictly
          default-expand-all
          clearable
          placeholder="不选则为顶级科室"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="负责人" prop="leader">
        <el-input
          v-model="form.leader"
          placeholder="请输入负责人"
          maxlength="64"
        />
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
