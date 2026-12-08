<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from "vue";
import dayjs from "dayjs";
import { ElMessageBox, type FormRules } from "element-plus";
import BisToolbar from "@/components/BisToolbar/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import {
  createUser,
  deleteUser,
  getGrantable,
  getRoleList,
  getRoleOrgs,
  getUserPage,
  resetUserPassword,
  updateUser,
  updateUserStatus,
  type GrantableRole,
  type SystemRoleItem,
  type SystemUserForm,
  type SystemUserItem
} from "@/api/modules/system";
import {
  flattenOrgNames,
  getOrgTree,
  orgNodeKey,
  type OrgTreeNode
} from "@/api/modules/org";
import { getHospitalList, type HospitalItem } from "@/api/modules/hospital";
import { getStaffOptions, type StaffItem } from "@/api/modules/staff";
import type { EnableStatus } from "@/api/http";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "SystemUser"
});

const canSave = hasPerms("system:user:save");
const canDelete = hasPerms("system:user:delete");

const columns: Array<BisTableColumn> = [
  { prop: "username", label: "用户名", width: 130 },
  { prop: "displayName", label: "显示名", width: 130 },
  { prop: "phone", label: "联系电话", width: 130 },
  { prop: "roleCodes", label: "角色", minWidth: 160, slot: "roles" },
  { prop: "hospitalIds", label: "授权医院", minWidth: 180, slot: "hospitals" },
  { prop: "status", label: "状态", width: 90, slot: "status" },
  { prop: "remark", label: "备注", minWidth: 140, showOverflowTooltip: true },
  { prop: "createTime", label: "创建时间", width: 170, slot: "createTime" },
  { label: "操作", width: 260, slot: "actions", fixed: "right" }
];

const query = reactive<{
  keyword: string;
  status?: EnableStatus;
  hospitalId?: string;
}>({
  keyword: "",
  status: undefined,
  hospitalId: undefined
});
const list = ref<Array<SystemUserItem>>([]);
const loading = ref(false);
const pageNo = ref(1);
const pageSize = ref(10);
const total = ref(0);
const roleOptions = ref<Array<SystemRoleItem>>([]);
/** 当前用户可授予的角色（服务端已按授权上限过滤），作为角色下拉数据源 */
const grantableRoles = ref<Array<GrantableRole>>([]);
const hospitalOptions = ref<Array<HospitalItem>>([]);

const dialogVisible = ref(false);
const dialogTitle = ref("");
const saving = ref(false);
const dialogRef = ref<InstanceType<typeof BisFormDialog>>();
const form = reactive<SystemUserForm>({
  username: "",
  displayName: "",
  phone: "",
  password: "",
  roleCodes: [],
  hospitalIds: [],
  staffId: undefined as string | undefined,
  status: 1,
  remark: ""
});

const rules: FormRules = {
  username: [
    { required: true, message: "请输入用户名", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_.-]{3,32}$/,
      message: "用户名只能包含字母、数字、下划线、点与中划线，长度 3~32",
      trigger: "blur"
    }
  ],
  displayName: [{ required: true, message: "请输入显示名", trigger: "blur" }],
  password: [
    {
      validator: (_rule, value, callback) => {
        if (!form.id && !value) {
          callback(new Error("新增用户必须设置密码"));
          return;
        }
        if (value && value.length < 8) {
          callback(new Error("密码长度不能少于 8 位"));
          return;
        }
        callback();
      },
      trigger: "blur"
    }
  ]
};

const hospitalNameMap = computed(() => {
  const map = new Map<string, string>();
  hospitalOptions.value.forEach(item => map.set(item.id, item.name));
  return map;
});

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

const roleNameMap = computed(() => {
  const map = new Map<string, string>();
  roleOptions.value.forEach(item => map.set(item.code, item.name));
  grantableRoles.value.forEach(item => {
    if (!map.has(item.code)) map.set(item.code, item.name);
  });
  return map;
});

/** 列表中角色显示为「名称（编码）」，无角色目录权限时只显示编码 */
function roleNames(codes?: Array<string>) {
  if (!codes?.length) return [];
  return codes.map(code => {
    const name = roleNameMap.value.get(code);
    return name ? `${name}（${code}）` : code;
  });
}

/** 由角色推导的数据范围摘要（只读）：用户可见范围 = 角色范围并集 ∩ 授权院区 */
const userScopeText = ref("—");
const orgNameMap = ref<Map<string, string>>(new Map());
let orgTreeLoaded = false;

async function loadOrgNames() {
  if (orgTreeLoaded || !hasPerms("hospital:list")) return;
  try {
    const tree: Array<OrgTreeNode> = await getOrgTree();
    orgNameMap.value = flattenOrgNames(tree);
    orgTreeLoaded = true;
  } catch {
    // 没有医院列表权限时以机构 ID 代替名称
  }
}

async function loadUserScopeSummary() {
  if (!form.roleCodes.length) {
    userScopeText.value = "未绑定角色，无数据范围";
    return;
  }
  if (form.roleCodes.includes("super_admin")) {
    userScopeText.value = "不受限（超级管理员）";
    return;
  }
  if (!hasPerms("system:role:list")) {
    userScopeText.value = "—（需要角色查看权限）";
    return;
  }
  await loadOrgNames();
  const roleIds = new Map(roleOptions.value.map(role => [role.code, role.id]));
  const keys = new Set<string>();
  await Promise.all(
    form.roleCodes.map(async code => {
      const roleId = roleIds.get(code);
      if (!roleId) return;
      try {
        (await getRoleOrgs(roleId)).forEach(item =>
          keys.add(orgNodeKey(item.orgType, item.orgId))
        );
      } catch {
        // 单个角色读取失败不影响其他角色
      }
    })
  );
  if (!keys.size) {
    userScopeText.value = "角色未绑定机构，看不到业务数据";
    return;
  }
  const names = Array.from(keys).map(
    key => orgNameMap.value.get(key) ?? key.split(":")[1]
  );
  userScopeText.value =
    names.length > 5
      ? `${names.slice(0, 5).join("、")} 等 ${names.length} 项`
      : names.join("、");
}

/** 角色变化后刷新范围摘要 */
watch(
  () => [...form.roleCodes],
  () => {
    if (!dialogVisible.value) return;
    void loadUserScopeSummary();
  }
);

/** 打开弹窗时刷新一次范围摘要 */
watch(
  () => dialogVisible.value,
  visible => {
    if (visible) void loadUserScopeSummary();
  }
);

function hospitalNames(ids?: Array<string>) {
  if (!ids?.length) return "—";
  return ids.map(id => hospitalNameMap.value.get(id) ?? id).join("、");
}

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function loadOptions() {
  // 角色目录与医院下拉分别需要 `system:role:list` 与 `hospital:list`，无权限时不请求
  if (hasPerms("system:role:list")) {
    try {
      roleOptions.value = await getRoleList();
    } catch (error) {
      message(errorText(error), { type: "error" });
    }
  }
  if (canSave) {
    // 可授予角色登录即可获取，非超级管理员只收到不超过自身权限的角色
    try {
      grantableRoles.value = (await getGrantable()).roles ?? [];
    } catch (error) {
      message(errorText(error), { type: "error" });
    }
  }
  if (hasPerms("hospital:list")) {
    try {
      hospitalOptions.value = await getHospitalList();
    } catch (error) {
      message(errorText(error), { type: "error" });
    }
  }
}

async function loadData() {
  loading.value = true;
  try {
    const result = await getUserPage({
      pageNo: pageNo.value,
      pageSize: pageSize.value,
      keyword: query.keyword.trim() || undefined,
      status: query.status,
      hospitalId: query.hospitalId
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
  form.username = "";
  form.displayName = "";
  form.phone = "";
  form.password = "";
  form.roleCodes = [];
  form.hospitalIds = [];
  form.staffId = undefined;
  staffOptions.value = [];
  form.status = 1;
  form.remark = "";
}

function handleCreate() {
  resetForm();
  dialogTitle.value = "新增用户";
  dialogVisible.value = true;
  loadStaffOptions();
}

function handleEdit(row: SystemUserItem) {
  resetForm();
  form.id = row.id;
  form.username = row.username;
  form.displayName = row.displayName;
  form.phone = row.phone ?? "";
  form.roleCodes = [...(row.roleCodes ?? [])];
  form.hospitalIds = [...(row.hospitalIds ?? [])];
  form.staffId = row.staffId;
  form.status = row.status;
  form.remark = row.remark ?? "";
  dialogTitle.value = "编辑用户";
  dialogVisible.value = true;
  loadStaffOptions();
}

const staffOptions = ref<Array<StaffItem>>([]);

/** 选择员工后带出显示名：员工属于哪个医院由用户的第一个授权医院决定 */
async function handleStaffChange(staffId?: string) {
  if (!staffId) return;
  const staff = staffOptions.value.find(item => item.id === staffId);
  if (staff) {
    form.displayName = staff.name;
    if (form.hospitalIds.length === 0) {
      form.hospitalIds = [staff.hospitalId];
    }
  }
}

/** 按第一个授权医院加载员工下拉；未选医院时为空 */
async function loadStaffOptions() {
  const hospitalId = form.hospitalIds[0];
  if (!hospitalId) {
    staffOptions.value = [];
    return;
  }
  try {
    staffOptions.value = await getStaffOptions(hospitalId);
  } catch {
    // 没有员工权限时静默降级为空列表，不阻塞用户管理
    staffOptions.value = [];
  }
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    if (form.id) {
      await updateUser(form.id, { ...form });
      message("用户已更新", { type: "success" });
    } else {
      await createUser({ ...form });
      message("用户已新增", { type: "success" });
    }
    dialogVisible.value = false;
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function handleToggleStatus(row: SystemUserItem) {
  const next: EnableStatus = row.status === 1 ? 0 : 1;
  try {
    await updateUserStatus(row.id, next);
    message(next === 1 ? "已启用" : "已停用", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleResetPassword(row: SystemUserItem) {
  let value: string;
  try {
    const result = await ElMessageBox.prompt(
      `为用户「${row.username}」设置新密码（不少于 8 位）`,
      "重置密码",
      {
        inputType: "password",
        confirmButtonText: "确认重置",
        cancelButtonText: "取消",
        inputValidator: (input: string) =>
          input && input.length >= 8 ? true : "密码长度不能少于 8 位"
      }
    );
    value = result.value;
  } catch {
    return;
  }
  try {
    await resetUserPassword(row.id, value);
    message("密码已重置", { type: "success" });
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleDelete(row: SystemUserItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除用户「${row.username}」？删除后不可恢复。`,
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
    await deleteUser(row.id);
    message("用户已删除", { type: "success" });
    await loadData();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

onMounted(async () => {
  await loadOptions();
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
      >
        <el-input
          v-model="query.keyword"
          placeholder="用户名 / 显示名"
          clearable
          @keyup.enter="handleSearch"
        />
        <el-select
          v-model="query.hospitalId"
          placeholder="授权医院"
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
        <template #roles="{ row }">
          <template v-if="row.roleCodes?.length">
            <el-tag
              v-for="(label, index) in roleNames(row.roleCodes)"
              :key="row.roleCodes[index]"
              class="tag-gap"
              size="small"
            >
              {{ label }}
            </el-tag>
          </template>
          <span v-else>—</span>
        </template>
        <template #hospitals="{ row }">
          {{ hospitalNames(row.hospitalIds) }}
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
            v-if="canSave"
            link
            type="primary"
            @click="handleEdit(row as SystemUserItem)"
          >
            编辑
          </el-button>
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="handleToggleStatus(row as SystemUserItem)"
          >
            {{ row.status === 1 ? "停用" : "启用" }}
          </el-button>
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="handleResetPassword(row as SystemUserItem)"
          >
            重置密码
          </el-button>
          <el-button
            v-if="canDelete"
            link
            type="danger"
            @click="handleDelete(row as SystemUserItem)"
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
      <el-form-item label="用户名" prop="username">
        <el-input
          v-model="form.username"
          placeholder="请输入用户名"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="显示名" prop="displayName">
        <el-input
          v-model="form.displayName"
          placeholder="请输入显示名"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="密码" prop="password">
        <el-input
          v-model="form.password"
          type="password"
          show-password
          :placeholder="form.id ? '留空则不修改口令' : '不少于 8 位'"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="关联员工">
        <el-select
          v-model="form.staffId"
          placeholder="选择员工后自动带出显示名"
          clearable
          filterable
          style="width: 100%"
          @change="handleStaffChange"
        >
          <el-option
            v-for="item in staffOptions"
            :key="item.id"
            :label="`${item.name}（${item.staffNo}）`"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="联系电话" prop="phone">
        <el-input
          v-model="form.phone"
          placeholder="请输入联系电话"
          maxlength="32"
        />
      </el-form-item>
      <el-form-item label="角色" prop="roleCodes">
        <el-select
          v-model="form.roleCodes"
          multiple
          collapse-tags
          collapse-tags-tooltip
          placeholder="请选择角色"
          style="width: 100%"
        >
          <el-option
            v-for="item in grantableRoles"
            :key="item.code"
            :label="`${item.name}（${item.code}）`"
            :value="item.code"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="授权医院" prop="hospitalIds">
        <el-select
          v-model="form.hospitalIds"
          multiple
          collapse-tags
          collapse-tags-tooltip
          placeholder="请选择授权医院"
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
      <el-form-item label="数据范围">
        <el-input :model-value="userScopeText" readonly />
        <p class="scope-hint">
          由角色绑定的机构推导，实际可见范围还要与授权医院取交集。
        </p>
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
.tag-gap {
  margin-right: 4px;
}

.scope-hint {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
