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
  createDictData,
  createDictType,
  deleteDictData,
  deleteDictType,
  listDictData,
  listDictTypes,
  updateDictData,
  updateDictType,
  type DictDataForm,
  type DictDataItem,
  type DictTypeForm,
  type DictTypeItem
} from "@/api/modules/dict";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";
import { clearDictCache } from "@/composables/useDict";

defineOptions({
  name: "SystemDict"
});

const canSave = hasPerms("system:dict:save");
const canDelete = hasPerms("system:dict:delete");

const keyword = ref("");
const types = ref<Array<DictTypeItem>>([]);
const typesLoading = ref(false);
const currentType = ref<DictTypeItem | null>(null);

const dataList = ref<Array<DictDataItem>>([]);
const dataLoading = ref(false);

const typeColumns: Array<BisTableColumn> = [
  { prop: "code", label: "编码", width: 140 },
  { prop: "name", label: "名称", minWidth: 120, showOverflowTooltip: true },
  {
    prop: "status",
    label: "状态",
    width: 80,
    slot: "typeStatus"
  }
];

const dataColumns: Array<BisTableColumn> = [
  { prop: "value", label: "字典值", width: 120 },
  {
    prop: "label",
    label: "显示文本",
    minWidth: 140,
    showOverflowTooltip: true
  },
  { prop: "sortOrder", label: "排序", width: 80 },
  { prop: "status", label: "状态", width: 80, slot: "dataStatus" },
  { prop: "remark", label: "备注", minWidth: 140, showOverflowTooltip: true },
  {
    prop: "operation",
    label: "操作",
    width: 140,
    fixed: "right",
    slot: "operation"
  }
];

const typeDialog = reactive({
  visible: false,
  editing: null as DictTypeItem | null
});
const dataDialog = reactive({
  visible: false,
  editing: null as DictDataItem | null
});
const typeForm = reactive<DictTypeForm>({
  code: "",
  name: "",
  status: 1,
  remark: ""
});
const dataForm = reactive<DictDataForm>({
  typeCode: "",
  value: "",
  label: "",
  sortOrder: 0,
  status: 1,
  remark: ""
});

const typeRules: FormRules = {
  code: [
    { required: true, message: "类型编码不能为空", trigger: "blur" },
    {
      pattern: /^[a-z][a-z0-9_]{1,63}$/,
      message: "只能为小写字母开头的小写字母、数字与下划线，长度 2~64",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "类型名称不能为空", trigger: "blur" }]
};
const dataRules: FormRules = {
  value: [{ required: true, message: "字典值不能为空", trigger: "blur" }],
  label: [{ required: true, message: "显示文本不能为空", trigger: "blur" }]
};
const typeFormRef = ref();
const dataFormRef = ref();

const selectedCode = computed(() => currentType.value?.code ?? "");

async function loadTypes() {
  typesLoading.value = true;
  try {
    types.value = await listDictTypes(keyword.value.trim() || undefined);
    if (types.value.length === 0) {
      currentType.value = null;
      dataList.value = [];
      return;
    }
    const stillExists = types.value.some(
      item => item.code === currentType.value?.code
    );
    if (!stillExists) selectType(types.value[0]);
  } catch (error) {
    message((error as Error)?.message || "加载字典类型失败", { type: "error" });
  } finally {
    typesLoading.value = false;
  }
}

async function loadData() {
  if (!currentType.value) {
    dataList.value = [];
    return;
  }
  dataLoading.value = true;
  try {
    dataList.value = await listDictData(currentType.value.code);
  } catch (error) {
    message((error as Error)?.message || "加载字典数据失败", { type: "error" });
  } finally {
    dataLoading.value = false;
  }
}

function selectType(row: DictTypeItem) {
  currentType.value = row;
  loadData();
}

function openTypeDialog(row?: DictTypeItem) {
  typeDialog.editing = row ?? null;
  typeForm.code = row?.code ?? "";
  typeForm.name = row?.name ?? "";
  typeForm.status = row?.status ?? 1;
  typeForm.remark = row?.remark ?? "";
  typeDialog.visible = true;
}

async function saveType() {
  await typeFormRef.value?.validate();
  const payload: DictTypeForm = {
    code: typeForm.code.trim(),
    name: typeForm.name.trim(),
    status: typeForm.status,
    remark: typeForm.remark?.trim() || undefined
  };
  if (typeDialog.editing) {
    await updateDictType(typeDialog.editing.id, payload);
  } else {
    await createDictType(payload);
  }
  clearDictCache();
  typeDialog.visible = false;
  message("字典类型已保存", { type: "success" });
  await loadTypes();
}

async function removeType(row: DictTypeItem) {
  await ElMessageBox.confirm(
    `确定删除字典类型「${row.name}」及其全部字典数据吗？`,
    "删除确认",
    { type: "warning" }
  );
  await deleteDictType(row.id);
  clearDictCache();
  message("字典类型已删除", { type: "success" });
  if (currentType.value?.id === row.id) currentType.value = null;
  await loadTypes();
}

function openDataDialog(row?: DictDataItem) {
  if (!currentType.value && !row) {
    message("请先选择左侧的字典类型", { type: "warning" });
    return;
  }
  dataDialog.editing = row ?? null;
  dataForm.typeCode = row?.typeCode ?? selectedCode.value;
  dataForm.value = row?.value ?? "";
  dataForm.label = row?.label ?? "";
  dataForm.sortOrder = row?.sortOrder ?? 0;
  dataForm.status = row?.status ?? 1;
  dataForm.remark = row?.remark ?? "";
  dataDialog.visible = true;
}

async function saveData() {
  await dataFormRef.value?.validate();
  const payload: DictDataForm = {
    typeCode: dataForm.typeCode,
    value: dataForm.value.trim(),
    label: dataForm.label.trim(),
    sortOrder: dataForm.sortOrder ?? 0,
    status: dataForm.status,
    remark: dataForm.remark?.trim() || undefined
  };
  if (dataDialog.editing) {
    await updateDictData(dataDialog.editing.id, payload);
  } else {
    await createDictData(payload);
  }
  clearDictCache();
  dataDialog.visible = false;
  message("字典数据已保存", { type: "success" });
  await loadData();
}

async function removeData(row: DictDataItem) {
  await ElMessageBox.confirm(`确定删除字典值「${row.label}」吗？`, "删除确认", {
    type: "warning"
  });
  await deleteDictData(row.id);
  clearDictCache();
  message("字典数据已删除", { type: "success" });
  await loadData();
}

async function toggleTypeStatus(row: DictTypeItem) {
  await updateDictType(row.id, {
    code: row.code,
    name: row.name,
    status: row.status === 1 ? 0 : 1,
    remark: row.remark
  });
  clearDictCache();
  await loadTypes();
}

async function toggleDataStatus(row: DictDataItem) {
  await updateDictData(row.id, {
    typeCode: row.typeCode,
    value: row.value,
    label: row.label,
    sortOrder: row.sortOrder,
    status: row.status === 1 ? 0 : 1,
    remark: row.remark
  });
  clearDictCache();
  await loadData();
}

onMounted(loadTypes);
</script>

<template>
  <div class="dict-page">
    <BisPageHeader
      title="数据字典"
      description="维护业务下拉使用的字典类型与字典值；停用后业务下拉立即不再显示。"
    />

    <el-row :gutter="16">
      <el-col :xs="24" :md="9">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>字典类型</span>
              <el-button
                v-if="canSave"
                type="primary"
                link
                @click="openTypeDialog()"
              >
                新增类型
              </el-button>
            </div>
          </template>
          <BisToolbar>
            <el-input
              v-model="keyword"
              placeholder="按编码或名称搜索"
              clearable
              style="width: 220px"
              @keyup.enter="loadTypes"
              @clear="loadTypes"
            />
            <el-button @click="loadTypes">查询</el-button>
          </BisToolbar>
          <BisDataTable
            :data="types"
            :columns="typeColumns"
            :loading="typesLoading"
            row-key="id"
            :show-pagination="false"
            highlight-current-row
            @row-click="selectType"
          >
            <template #typeStatus="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'">
                {{ row.status === 1 ? "启用" : "停用" }}
              </el-tag>
            </template>
          </BisDataTable>
        </el-card>
      </el-col>

      <el-col :xs="24" :md="15">
        <el-card shadow="never">
          <template #header>
            <div class="card-header">
              <span>
                字典数据
                <el-tag v-if="currentType" class="ml-2" type="info">
                  {{ currentType.name }}（{{ currentType.code }}）
                </el-tag>
              </span>
              <el-button
                v-if="canSave"
                type="primary"
                link
                @click="openDataDialog()"
              >
                新增数据
              </el-button>
            </div>
          </template>
          <BisDataTable
            :data="dataList"
            :columns="dataColumns"
            :loading="dataLoading"
            :show-pagination="false"
          >
            <template #dataStatus="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'">
                {{ row.status === 1 ? "启用" : "停用" }}
              </el-tag>
            </template>
            <template #operation="{ row }">
              <el-button
                v-if="canSave"
                link
                type="primary"
                @click="openDataDialog(row as DictDataItem)"
              >
                编辑
              </el-button>
              <el-button
                v-if="canSave"
                link
                type="warning"
                @click="toggleDataStatus(row as DictDataItem)"
              >
                {{ row.status === 1 ? "停用" : "启用" }}
              </el-button>
              <el-button
                v-if="canDelete"
                link
                type="danger"
                @click="removeData(row as DictDataItem)"
              >
                删除
              </el-button>
            </template>
          </BisDataTable>
          <div v-if="!dataList.length" class="empty-tip">
            该类型下暂无字典数据
          </div>
        </el-card>
      </el-col>
    </el-row>

    <div v-if="canSave || canDelete" class="type-actions">
      <template v-if="currentType">
        <el-button v-if="canSave" @click="openTypeDialog(currentType)"
          >编辑当前类型</el-button
        >
        <el-button v-if="canSave" @click="toggleTypeStatus(currentType)">
          {{ currentType.status === 1 ? "停用当前类型" : "启用当前类型" }}
        </el-button>
        <el-button
          v-if="canDelete"
          type="danger"
          plain
          @click="removeType(currentType)"
        >
          删除当前类型
        </el-button>
      </template>
    </div>

    <BisFormDialog
      v-model="typeDialog.visible"
      :title="typeDialog.editing ? '编辑字典类型' : '新增字典类型'"
      width="520px"
      @confirm="saveType"
    >
      <el-form
        ref="typeFormRef"
        :model="typeForm"
        :rules="typeRules"
        label-width="90px"
      >
        <el-form-item label="类型编码" prop="code">
          <el-input
            v-model="typeForm.code"
            :disabled="!!typeDialog.editing"
            maxlength="64"
          />
        </el-form-item>
        <el-form-item label="类型名称" prop="name">
          <el-input v-model="typeForm.name" maxlength="64" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch
            v-model="typeForm.status"
            :active-value="1"
            :inactive-value="0"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="typeForm.remark" type="textarea" maxlength="255" />
        </el-form-item>
      </el-form>
    </BisFormDialog>

    <BisFormDialog
      v-model="dataDialog.visible"
      :title="dataDialog.editing ? '编辑字典数据' : '新增字典数据'"
      width="520px"
      @confirm="saveData"
    >
      <el-form
        ref="dataFormRef"
        :model="dataForm"
        :rules="dataRules"
        label-width="90px"
      >
        <el-form-item label="所属类型">
          <el-input :model-value="dataForm.typeCode" disabled />
        </el-form-item>
        <el-form-item label="字典值" prop="value">
          <el-input
            v-model="dataForm.value"
            :disabled="!!dataDialog.editing"
            maxlength="64"
          />
        </el-form-item>
        <el-form-item label="显示文本" prop="label">
          <el-input v-model="dataForm.label" maxlength="128" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number
            v-model="dataForm.sortOrder"
            :min="0"
            :max="999999"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch
            v-model="dataForm.status"
            :active-value="1"
            :inactive-value="0"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="dataForm.remark" type="textarea" maxlength="255" />
        </el-form-item>
      </el-form>
    </BisFormDialog>
  </div>
</template>

<style scoped>
.dict-page {
  padding: 16px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.empty-tip {
  padding: 24px 0;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.type-actions {
  display: flex;
  gap: 8px;
  margin-top: 12px;
}

.ml-2 {
  margin-left: 8px;
}
</style>
