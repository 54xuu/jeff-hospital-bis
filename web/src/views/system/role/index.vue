<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from "vue";
import dayjs from "dayjs";
import { ElMessageBox, type FormRules } from "element-plus";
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
  getRoleOrgs,
  saveRoleOrgs,
  updateRole,
  type Grantable,
  type GrantablePermission,
  type RoleOrgItem,
  type RoleOrgType,
  type SystemRoleForm,
  type SystemRoleItem
} from "@/api/modules/system";
import {
  flattenOrgNames,
  getOrgTree,
  orgNodeKey,
  type OrgTreeNode
} from "@/api/modules/org";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "SystemRole"
});

const canSave = hasPerms("system:role:save");
const canDelete = hasPerms("system:role:delete");
/** 数据范围保存走独立权限码 `system:role:org`，与角色本身编辑分开授权 */
const canSaveOrgScope = canSave && hasPerms("system:role:org");
/** 数据范围树需要医院列表权限才能读到三级组织机构 */
const canReadOrgTree = hasPerms("hospital:list");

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
  {
    prop: "orgScope",
    label: "数据范围",
    minWidth: 200,
    slot: "orgScope",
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

/** 权限树实例：编辑已有角色时需要按角色权限重新勾选 */
const permissionTreeRef = ref();

/** 数据范围树实例 */
const orgScopeTreeRef = ref();

/** 三级组织机构树：角色数据范围选择用 */
const orgTree = ref<Array<OrgTreeNode>>([]);
/** 「类型:ID → 名称」映射，用于列表与弹窗回显 */
const orgNameMap = ref<Map<string, string>>(new Map());
/** 角色 ID → 已绑定机构 */
const roleOrgMap = ref<Map<string, Array<RoleOrgItem>>>(new Map());
/** 当前弹窗的机构勾选，节点 key 为「类型:ID」 */
const selectedOrgKeys = ref<Array<string>>([]);

interface OrgScopeOption {
  key: string;
  label: string;
  children: Array<OrgScopeOption>;
}

/** 组织机构树 → 带勾选 key 的选项树 */
const orgScopeTreeData = computed<Array<OrgScopeOption>>(() => {
  const convert = (nodes: Array<OrgTreeNode>): Array<OrgScopeOption> =>
    nodes.map(node => ({
      key: orgNodeKey(node.type, node.id),
      label: node.name,
      children: node.children?.length ? convert(node.children) : []
    }));
  return convert(orgTree.value);
});

/** 列表摘要：未绑定即无数据（严格模式） */
function orgScopeSummary(roleId: string) {
  const items = roleOrgMap.value.get(roleId) ?? [];
  if (!items.length) return "未绑定（无数据）";
  const names = items.map(
    item =>
      orgNameMap.value.get(orgNodeKey(item.orgType, item.orgId)) ?? item.orgId
  );
  return names.length > 3
    ? `${names.slice(0, 3).join("、")} 等 ${names.length} 项`
    : names.join("、");
}

/** 权限树节点的过滤关键字 */
const permissionKeyword = ref("");

/** 权限树：模块为父节点、权限码为叶子，按关键字过滤后用 Tree 展示（支持全选） */
const permissionTree = computed(() => {
  const keyword = permissionKeyword.value.trim().toLowerCase();
  return permissionGroups.value
    .map(group => {
      const items = keyword
        ? group.items.filter(
            item =>
              item.name.toLowerCase().includes(keyword) ||
              item.code.toLowerCase().includes(keyword)
          )
        : group.items;
      return {
        key: `module:${group.module}`,
        label: group.label,
        children: items.map(item => ({ key: item.code, label: item.name }))
      };
    })
    .filter(node => node.children.length > 0);
});

/** 打开弹窗或切换角色时按表单里的权限码回填勾选状态 */
watch(
  () => dialogVisible.value,
  visible => {
    if (!visible) return;
    nextTick(() => {
      permissionTreeRef.value?.setCheckedKeys(form.permissions, false);
      orgScopeTreeRef.value?.setCheckedKeys(selectedOrgKeys.value, false);
    });
  }
);

/** 组织机构和角色机构绑定：缺少相应权限码时静默跳过，不阻塞角色编辑 */
async function loadOrgScopeData() {
  if (canReadOrgTree && !orgTree.value.length) {
    try {
      orgTree.value = await getOrgTree();
      orgNameMap.value = flattenOrgNames(orgTree.value);
    } catch (error) {
      message(errorText(error), { type: "error" });
    }
  }
  if (!hasPerms("system:role:list")) return;
  const map = new Map<string, Array<RoleOrgItem>>();
  await Promise.all(
    list.value.map(async role => {
      try {
        map.set(role.id, await getRoleOrgs(role.id));
      } catch {
        map.set(role.id, []);
      }
    })
  );
  roleOrgMap.value = map;
}

/** 勾选 → 机构数组；树节点 key 形如 `DEPT:900000000000001201` */
function selectedOrgItems(): Array<RoleOrgItem> {
  return selectedOrgKeys.value.map(key => {
    const [orgType, orgId] = key.split(":");
    return { orgType: orgType as RoleOrgType, orgId };
  });
}

function onOrgScopeCheck(keys: Array<string | number>) {
  selectedOrgKeys.value = keys.filter(
    key => typeof key === "string"
  ) as Array<string>;
}

/** 树勾选 → 权限码数组 */
function onPermissionCheck(keys: Array<string | number>) {
  form.permissions = keys.filter(
    key => typeof key === "string" && !String(key).startsWith("module:")
  ) as string[];
}

/** 全选/清空 */
function checkAllPermissions(checked: boolean) {
  form.permissions = checked
    ? permissionTree.value.flatMap(node =>
        node.children.map(child => child.key)
      )
    : [];
}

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
  await loadOrgScopeData();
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
  selectedOrgKeys.value = [];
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
  selectedOrgKeys.value = (roleOrgMap.value.get(row.id) ?? []).map(item =>
    orgNodeKey(item.orgType, item.orgId)
  );
  dialogTitle.value = "编辑角色";
  dialogVisible.value = true;
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    let roleId = form.id;
    if (form.id) {
      await updateRole(form.id, { ...form });
      message("角色已更新", { type: "success" });
    } else {
      const created = await createRole({ ...form });
      roleId = created.id;
      message("角色已新增", { type: "success" });
    }
    // 数据范围全量替换：新建角色没有绑定时即严格模式下的「无数据」
    if (roleId && canSaveOrgScope) {
      await saveRoleOrgs(roleId, selectedOrgItems());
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
        <template #orgScope="{ row }">
          {{ orgScopeSummary((row as SystemRoleItem).id) }}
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
        <div class="permission-tree">
          <div class="permission-tree__toolbar">
            <el-input
              v-model="permissionKeyword"
              placeholder="搜索权限名称或编码"
              clearable
              class="permission-tree__search"
            />
            <el-button link type="primary" @click="checkAllPermissions(true)"
              >全选</el-button
            >
            <el-button link @click="checkAllPermissions(false)">清空</el-button>
          </div>
          <el-tree
            ref="permissionTreeRef"
            :data="permissionTree"
            node-key="key"
            show-checkbox
            default-expand-all
            :props="{ label: 'label', children: 'children' }"
            :default-checked-keys="form.permissions"
            :check-strictly="true"
            @check="(_, info) => onPermissionCheck(info.checkedKeys)"
          />
        </div>
      </el-form-item>
      <el-form-item v-if="canSaveOrgScope" label="数据范围">
        <div class="permission-tree">
          <p class="org-scope__hint">
            角色只能看到所绑定机构的数据；未绑定时不贡献任何数据（严格模式）。勾选父节点不会自动包含下级节点。
          </p>
          <el-tree
            ref="orgScopeTreeRef"
            :data="orgScopeTreeData"
            node-key="key"
            show-checkbox
            default-expand-all
            :props="{ label: 'label', children: 'children' }"
            :check-strictly="true"
            @check="(_, info) => onOrgScopeCheck(info.checkedKeys)"
          />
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
.permission-tree {
  width: 100%;
  max-height: 360px;
  padding: 8px;
  overflow: auto;
  border: 1px solid var(--el-border-color-light);
  border-radius: 6px;

  &__toolbar {
    display: flex;
    gap: 8px;
    align-items: center;
    margin-bottom: 8px;
  }

  &__search {
    flex: 1;
  }
}

.org-scope__hint {
  margin: 0 0 8px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}
</style>
