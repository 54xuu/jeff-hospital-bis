<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import dayjs from "dayjs";
import { ElMessageBox, type FormRules } from "element-plus";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import {
  createRole,
  deleteRole,
  getGrantable,
  getRoleList,
  updateRole,
  type Grantable,
  type GrantablePermission,
  type SystemRoleForm,
  type SystemRoleItem
} from "@/api/modules/system";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "SystemRole"
});

const canSave = hasPerms("system:role:save");
const canDelete = hasPerms("system:role:delete");

const moduleLabels: Record<string, string> = {
  system: "系统管理",
  hospital: "医院管理",
  dept: "科室管理",
  patient: "患者管理"
};

const columns: Array<BisTableColumn> = [
  { prop: "code", label: "角色编码", width: 160 },
  { prop: "name", label: "角色名称", width: 160 },
  {
    prop: "permissions",
    label: "权限码",
    minWidth: 260,
    slot: "permissions",
    showOverflowTooltip: true
  },
  { prop: "status", label: "状态", width: 90, slot: "status" },
  { prop: "remark", label: "备注", minWidth: 140, showOverflowTooltip: true },
  { prop: "createTime", label: "创建时间", width: 170, slot: "createTime" },
  { label: "操作", width: 200, slot: "actions", fixed: "right" }
];

const list = ref<Array<SystemRoleItem>>([]);
const loading = ref(false);
/** 仅包含当前用户可授予的权限码（非超级管理员不超过自身权限） */
const permissionOptions = ref<Array<GrantablePermission>>([]);
const grantable = ref<Grantable | null>(null);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const dialogRef = ref<InstanceType<typeof BisFormDialog>>();
const form = reactive<SystemRoleForm>({
  code: "",
  name: "",
  permissions: [],
  status: 1,
  remark: ""
});

const rules: FormRules = {
  code: [
    { required: true, message: "请输入角色编码", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_.-]{2,64}$/,
      message: "角色编码只能包含字母、数字、下划线、点与中划线，长度 2~64",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "请输入角色名称", trigger: "blur" }]
};

/** 权限码按所属模块分组展示 */
const permissionGroups = computed(() => {
  const groups = new Map<string, Array<GrantablePermission>>();
  permissionOptions.value.forEach(item => {
    const module = item.module || "other";
    if (!groups.has(module)) groups.set(module, []);
    groups.get(module)?.push(item);
  });
  return Array.from(groups.entries()).map(([module, items]) => ({
    module,
    label: moduleLabels[module] ?? module,
    items
  }));
});

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function permissionText(permissions?: Array<string>) {
  return permissions?.length ? permissions.join("、") : "—";
}

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function loadData() {
  loading.value = true;
  try {
    list.value = await getRoleList();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    loading.value = false;
  }
}

const isSuperAdmin = computed(() => grantable.value?.superAdmin === true);

/** 当前用户可管理的角色编码：非超级管理员只能改权限不超过自身的角色，内置超级管理员角色不可改 */
const manageableRoleCodes = computed(
  () => new Set(grantable.value?.roles.map(item => item.code) ?? [])
);

function canManageRole(row: SystemRoleItem) {
  return isSuperAdmin.value || manageableRoleCodes.value.has(row.code);
}

async function loadGrantable() {
  try {
    const result = await getGrantable();
    grantable.value = result;
    permissionOptions.value = result.permissions ?? [];
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

function handleSearch() {
  void loadData();
}

function resetForm() {
  form.id = undefined;
  form.code = "";
  form.name = "";
  form.permissions = [];
  form.status = 1;
  form.remark = "";
}

function handleCreate() {
  resetForm();
  dialogTitle.value = "新增角色";
  dialogVisible.value = true;
}

function handleEdit(row: SystemRoleItem) {
  resetForm();
  form.id = row.id;
  form.code = row.code;
  form.name = row.name;
  form.permissions = [...(row.permissions ?? [])];
  form.status = row.status;
  form.remark = row.remark ?? "";
  dialogTitle.value = "编辑角色";
  dialogVisible.value = true;
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    if (form.id) {
      await updateRole(form.id, { ...form });
      message("角色已更新", { type: "success" });
    } else {
      await createRole({ ...form });
      message("角色已新增", { type: "success" });
    }
    dialogVisible.value = false;
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

/** 后端未提供独立的角色启停接口，通过编辑接口提交完整字段 */
async function handleToggleStatus(row: SystemRoleItem) {
  const next: EnableStatus = row.status === 1 ? 0 : 1;
  try {
    await updateRole(row.id, {
      code: row.code,
      name: row.name,
      status: next,
      remark: row.remark,
      permissions: row.permissions ?? []
    });
    message(next === 1 ? "已启用" : "已停用", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleDelete(row: SystemRoleItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除角色「${row.name}（${row.code}）」？删除后不可恢复。`,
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
    await deleteRole(row.id);
    message("角色已删除", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

onMounted(async () => {
  await loadGrantable();
  await loadData();
});
</script>

<template>
  <div class="page">
    <BisPageHeader title="角色管理" description="角色与权限码配置" />
    <el-card class="page-card">
      <BisToolbar
        :show-create="canSave"
        @search="handleSearch"
        @create="handleCreate"
      />

      <BisDataTable
        :data="list"
        :columns="columns"
        :loading="loading"
        :show-pagination="false"
      >
        <template #permissions="{ row }">
          {{ permissionText(row.permissions) }}
        </template>
        <template #createTime="{ row }">
          {{ formatTime(row.createTime) }}
        </template>
        <template #status="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? "启用" : "停用" }}
          </el-tag>
        </template>
        <template #actions="{ row }">
          <el-button
            v-if="canSave && canManageRole(row as SystemRoleItem)"
            link
            type="primary"
            @click="handleEdit(row as SystemRoleItem)"
          >
            编辑
          </el-button>
          <el-button
            v-if="canSave && canManageRole(row as SystemRoleItem)"
            link
            type="primary"
            @click="handleToggleStatus(row as SystemRoleItem)"
          >
            {{ row.status === 1 ? "停用" : "启用" }}
          </el-button>
          <el-button
            v-if="canDelete && canManageRole(row as SystemRoleItem)"
            link
            type="danger"
            @click="handleDelete(row as SystemRoleItem)"
          >
            删除
          </el-button>
          <span
            v-if="
              (canSave || canDelete) && !canManageRole(row as SystemRoleItem)
            "
            class="action-hint"
          >
            无权管理
          </span>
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
      <el-form-item label="角色编码" prop="code">
        <el-input
          v-model="form.code"
          placeholder="如 nurse"
          maxlength="64"
          :disabled="!!form.id"
        />
      </el-form-item>
      <el-form-item label="角色名称" prop="name">
        <el-input
          v-model="form.name"
          placeholder="请输入角色名称"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="权限码" prop="permissions">
        <div class="permission-groups">
          <div
            v-for="group in permissionGroups"
            :key="group.module"
            class="permission-group"
          >
            <p class="permission-group__title">{{ group.label }}</p>
            <el-checkbox-group v-model="form.permissions">
              <el-checkbox
                v-for="item in group.items"
                :key="item.code"
                :value="item.code"
              >
                {{ item.name }}
              </el-checkbox>
            </el-checkbox-group>
          </div>
        </div>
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

<style lang="scss" scoped>
.permission-groups {
  width: 100%;
}

.action-hint {
  font-size: 12px;
  color: var(--el-text-color-placeholder);
}

.permission-group {
  padding: 8px 0;

  &__title {
    margin: 0 0 4px;
    font-size: 13px;
    color: var(--el-text-color-regular);
  }
}
</style>
