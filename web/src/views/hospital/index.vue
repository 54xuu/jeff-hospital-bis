<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { ElMessageBox, type FormRules, type UploadFile } from "element-plus";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import BisDictSelect from "@/components/BisDictSelect/index.vue";
import BisDictTag from "@/components/BisDictTag/index.vue";
import CampusIcon from "~icons/ep/location";
import DeptIcon from "~icons/ep/first-aid-kit";
import OrgIcon from "~icons/ep/office-building";
import {
  createOrg,
  deleteOrg,
  getOrgTree,
  updateOrg,
  updateOrgStatus,
  uploadOrgLogo,
  type OrgForm,
  type OrgTreeNode
} from "@/api/modules/org";
import {
  createHospital,
  deleteHospital,
  updateHospital,
  updateHospitalStatus,
  type HospitalForm,
  type HospitalItem
} from "@/api/modules/hospital";
import {
  createDept,
  deleteDept,
  updateDept,
  updateDeptStatus,
  type DeptForm
} from "@/api/modules/dept";
import type { EnableStatus } from "@/api/http";
import { hasPerms, isSuperAdmin } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({
  name: "HospitalIndex"
});

// 医院与院区位于组织架构顶层，后端要求超级管理员；科室由 `dept:*` 权限码与数据范围共同约束
const canSaveOrg = isSuperAdmin() && hasPerms("hospital:save");
const canDeleteOrg = isSuperAdmin() && hasPerms("hospital:delete");
const canSaveDept = hasPerms("dept:save");
const canDeleteDept = hasPerms("dept:delete");

type DialogKind = "org" | "campus" | "dept";

const tree = ref<Array<OrgTreeNode>>([]);
const loading = ref(false);
const selectedId = ref<string>();

const dialogVisible = ref(false);
const dialogKind = ref<DialogKind>("org");
const dialogTitle = ref("");
const saving = ref(false);
const dialogRef = ref<InstanceType<typeof BisFormDialog>>();

const orgForm = reactive<OrgForm>({
  code: "",
  name: "",
  address: "",
  phone: "",
  sortOrder: 0,
  status: 1,
  logoUrl: "",
  remark: ""
});
const campusForm = reactive<HospitalForm>({
  orgId: undefined,
  code: "",
  name: "",
  level: "",
  nature: "",
  address: "",
  phone: "",
  bedCount: undefined,
  sortOrder: 0,
  status: 1,
  logoUrl: "",
  remark: ""
});
const deptForm = reactive<DeptForm>({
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

/** 院区 / 科室编辑时需要保留的上级上下文 */
const contextOrgId = ref<string>();
const contextCampusId = ref<string>();
const inputKeyword = ref("");

/** 待上传的医院 Logo 文件与本地预览地址 */
const logoFile = ref<File | null>(null);
const logoPreview = ref("");

const orgRules: FormRules = {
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

const campusRules: FormRules = {
  code: [
    { required: true, message: "请输入院区编码", trigger: "blur" },
    {
      pattern: /^[A-Za-z0-9_-]{2,32}$/,
      message: "院区编码只能包含字母、数字、下划线与中划线，长度 2~32",
      trigger: "blur"
    }
  ],
  name: [{ required: true, message: "请输入院区名称", trigger: "blur" }]
};

const deptRules: FormRules = {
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

const dialogRules = computed<FormRules>(() => {
  if (dialogKind.value === "org") return orgRules;
  if (dialogKind.value === "campus") return campusRules;
  return deptRules;
});

const dialogModel = computed<Recordable>(() => {
  if (dialogKind.value === "org") return orgForm;
  if (dialogKind.value === "campus") return campusForm;
  return deptForm;
});

/** 查找节点与其父节点：详情面板与新增操作都需要知道上级 */
function findNode(
  id: string | undefined,
  nodes: Array<OrgTreeNode> = tree.value,
  parent: OrgTreeNode | null = null
): { node: OrgTreeNode; parent: OrgTreeNode | null } | null {
  if (!id) return null;
  for (const node of nodes) {
    if (node.id === id) return { node, parent };
    if (node.children?.length) {
      const found = findNode(id, node.children, node);
      if (found) return found;
    }
  }
  return null;
}

const selection = computed(() => findNode(selectedId.value));
const selected = computed(() => selection.value?.node ?? null);

/** 父节点索引：科室可能多级，向上回溯需要完整的父链 */
const parentIdMap = computed(() => {
  const map = new Map<string, string>();
  const walk = (nodes: Array<OrgTreeNode>) => {
    nodes.forEach(node => {
      if (node.children?.length) {
        node.children.forEach(child => map.set(child.id, node.id));
        walk(node.children);
      }
    });
  };
  walk(tree.value);
  return map;
});

/** 节点所属院区：院区自身或向上回溯到院区节点 */
function campusOf(node: OrgTreeNode | null): OrgTreeNode | null {
  let current = node;
  while (current) {
    if (current.type === "CAMPUS") return current;
    const parentId = parentIdMap.value.get(current.id);
    current = parentId ? (findNode(parentId)?.node ?? null) : null;
  }
  return null;
}

/** 院区节点：本级为院区时取自身，科室时向上回溯 */
const selectedCampus = computed(() => campusOf(selected.value));

/** 科室上级候选：所属院区的科室树，编辑时排除自身及其下级 */
const deptParentOptions = computed<Array<OrgTreeNode>>(() => {
  const campus = selectedCampus.value;
  if (!campus?.children?.length) return [];
  return filterTree(campus.children, deptForm.id);
});

const stats = computed(() => {
  let campusCount = 0;
  let deptCount = 0;
  const countDepts = (nodes: Array<OrgTreeNode>) => {
    nodes.forEach(node => {
      deptCount += 1;
      if (node.children?.length) countDepts(node.children);
    });
  };
  tree.value.forEach(node => {
    campusCount += node.children?.length ?? 0;
    node.children?.forEach(campus => {
      if (campus.children?.length) countDepts(campus.children);
    });
  });
  return { orgCount: tree.value.length, campusCount, deptCount };
});

const filteredTree = computed<Array<OrgTreeNode>>(() => {
  const keyword = inputKeyword.value.trim();
  if (!keyword) return tree.value;
  const filter = (nodes: Array<OrgTreeNode>): Array<OrgTreeNode> =>
    nodes.reduce<Array<OrgTreeNode>>((kept, node) => {
      const children = node.children ? filter(node.children) : [];
      if (node.name.includes(keyword) || node.code.includes(keyword)) {
        kept.push({ ...node, children });
      } else if (children.length) {
        kept.push({ ...node, children });
      }
      return kept;
    }, []);
  return filter(tree.value);
});

function filterTree(
  nodes: Array<OrgTreeNode>,
  excludeId?: string
): Array<OrgTreeNode> {
  return nodes
    .filter(node => node.id !== excludeId)
    .map(node => ({
      ...node,
      children: node.children ? filterTree(node.children, excludeId) : []
    }));
}

function nodeIcon(type: OrgTreeNode["type"]) {
  if (type === "ORG") return OrgIcon;
  return type === "CAMPUS" ? CampusIcon : DeptIcon;
}

function typeLabel(type: OrgTreeNode["type"]) {
  if (type === "ORG") return "医院";
  return type === "CAMPUS" ? "院区" : "科室";
}

function errorText(error: unknown) {
  return (error as Error)?.message || "操作失败";
}

function releaseLogoPreview() {
  if (logoPreview.value.startsWith("blob:")) {
    URL.revokeObjectURL(logoPreview.value);
  }
}

function clearLogoPreview() {
  releaseLogoPreview();
  logoPreview.value = "";
}

async function loadTree(keepSelection = true) {
  loading.value = true;
  try {
    tree.value = await getOrgTree();
    if (keepSelection && selectedId.value && !findNode(selectedId.value)) {
      selectedId.value = undefined;
    }
    if (!keepSelection) {
      selectedId.value = tree.value[0]?.id;
    }
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    loading.value = false;
  }
}

function handleNodeClick(node: OrgTreeNode) {
  selectedId.value = node.id;
}

function handleLogoChange(uploadFile: UploadFile) {
  const raw = uploadFile.raw;
  if (!raw) return;
  if (!["image/png", "image/jpeg", "image/webp"].includes(raw.type)) {
    message("Logo 只支持 PNG、JPG、WEBP 格式", { type: "warning" });
    return;
  }
  if (raw.size > 2 * 1024 * 1024) {
    message("Logo 图片不能超过 2MB", { type: "warning" });
    return;
  }
  releaseLogoPreview();
  logoFile.value = raw;
  logoPreview.value = URL.createObjectURL(raw);
}

function clearLogo() {
  orgForm.logoUrl = "";
  logoFile.value = null;
  clearLogoPreview();
}

function openDialog(kind: DialogKind, title: string) {
  dialogKind.value = kind;
  dialogTitle.value = title;
  dialogVisible.value = true;
}

function handleCreateOrg() {
  contextOrgId.value = undefined;
  orgForm.id = undefined;
  orgForm.code = "";
  orgForm.name = "";
  orgForm.address = "";
  orgForm.phone = "";
  orgForm.sortOrder = 0;
  orgForm.status = 1;
  orgForm.logoUrl = "";
  orgForm.remark = "";
  logoFile.value = null;
  clearLogoPreview();
  openDialog("org", "新增医院");
}

function handleCreateCampus(parent: OrgTreeNode) {
  contextOrgId.value = parent.id;
  campusForm.id = undefined;
  campusForm.orgId = parent.id;
  campusForm.code = "";
  campusForm.name = "";
  campusForm.level = "";
  campusForm.nature = "";
  campusForm.address = "";
  campusForm.phone = "";
  campusForm.bedCount = undefined;
  campusForm.sortOrder = 0;
  campusForm.status = 1;
  campusForm.logoUrl = "";
  campusForm.remark = "";
  openDialog("campus", `新增院区 · ${parent.name}`);
}

function handleCreateDept(campus: OrgTreeNode, parent?: OrgTreeNode) {
  contextCampusId.value = campus.id;
  deptForm.id = undefined;
  deptForm.hospitalId = campus.id;
  deptForm.code = "";
  deptForm.name = "";
  deptForm.type = undefined;
  deptForm.parentId = parent?.id;
  deptForm.leader = "";
  deptForm.sortOrder = 0;
  deptForm.status = 1;
  deptForm.remark = "";
  openDialog(
    "dept",
    parent ? `新增下级科室 · ${parent.name}` : `新增科室 · ${campus.name}`
  );
}

function handleEditOrg(node: OrgTreeNode) {
  contextOrgId.value = undefined;
  orgForm.id = node.id;
  orgForm.code = node.code;
  orgForm.name = node.name;
  orgForm.address = node.address ?? "";
  orgForm.phone = node.phone ?? "";
  orgForm.sortOrder = node.sortOrder ?? 0;
  orgForm.status = node.status;
  orgForm.logoUrl = node.logoUrl ?? "";
  orgForm.remark = node.remark ?? "";
  logoFile.value = null;
  clearLogoPreview();
  logoPreview.value = node.logoUrl ?? "";
  openDialog("org", "编辑医院");
}

function handleEditCampus(node: OrgTreeNode) {
  const found = findNode(node.id);
  contextOrgId.value = found?.parent?.id;
  campusForm.id = node.id;
  campusForm.orgId = found?.parent?.id;
  campusForm.code = node.code;
  campusForm.name = node.name;
  campusForm.level = node.level ?? "";
  campusForm.nature = node.nature ?? "";
  campusForm.address = node.address ?? "";
  campusForm.phone = node.phone ?? "";
  campusForm.bedCount = node.bedCount;
  campusForm.sortOrder = node.sortOrder ?? 0;
  campusForm.status = node.status;
  campusForm.logoUrl = node.logoUrl ?? "";
  campusForm.remark = node.remark ?? "";
  openDialog("campus", "编辑院区");
}

function handleEditDept(node: OrgTreeNode) {
  const found = findNode(node.id);
  contextCampusId.value = campusOf(node)?.id;
  deptForm.id = node.id;
  deptForm.hospitalId = contextCampusId.value ?? "";
  deptForm.code = node.code;
  deptForm.name = node.name;
  deptForm.type = (node.deptType as DeptForm["type"]) ?? undefined;
  deptForm.parentId =
    found?.parent?.type === "CAMPUS" ? undefined : found?.parent?.id;
  deptForm.leader = node.leader ?? "";
  deptForm.sortOrder = node.sortOrder ?? 0;
  deptForm.status = node.status;
  deptForm.remark = node.remark ?? "";
  openDialog("dept", "编辑科室");
}

function handleCreateChildDept(node: OrgTreeNode) {
  const campus = campusOf(node);
  if (!campus) return;
  handleCreateDept(campus, node);
}

async function handleSave() {
  if (!(await dialogRef.value?.validate())) return;
  saving.value = true;
  try {
    if (dialogKind.value === "org") {
      if (orgForm.id) {
        await updateOrg(orgForm.id, { ...orgForm });
        message("医院已更新", { type: "success" });
      } else {
        await createOrg({ ...orgForm });
        message("医院已新增", { type: "success" });
      }
      if (logoFile.value) {
        const target =
          orgForm.id ?? tree.value.find(node => node.code === orgForm.code)?.id;
        if (target) {
          await uploadOrgLogo(target, logoFile.value);
          message("医院 Logo 已更新", { type: "success" });
        }
      }
    } else if (dialogKind.value === "campus") {
      const form: HospitalForm = { ...campusForm, orgId: contextOrgId.value };
      if (campusForm.id) {
        await updateHospital(campusForm.id, form);
        message("院区已更新", { type: "success" });
      } else {
        await createHospital(form);
        message("院区已新增", { type: "success" });
      }
    } else {
      const form: DeptForm = {
        ...deptForm,
        hospitalId: contextCampusId.value ?? deptForm.hospitalId
      };
      if (deptForm.id) {
        await updateDept(deptForm.id, form);
        message("科室已更新", { type: "success" });
      } else {
        await createDept(form);
        message("科室已新增", { type: "success" });
      }
    }
    dialogVisible.value = false;
    logoFile.value = null;
    clearLogoPreview();
    await loadTree();
  } catch (error) {
    message(errorText(error), { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function handleToggleStatus(node: OrgTreeNode) {
  const next: EnableStatus = node.status === 1 ? 0 : 1;
  try {
    if (node.type === "ORG") {
      await updateOrgStatus(node.id, next);
    } else if (node.type === "CAMPUS") {
      await updateHospitalStatus(node.id, next as HospitalItem["status"]);
    } else {
      await updateDeptStatus(node.id, next);
    }
    message(next === 1 ? "已启用" : "已停用", { type: "success" });
    await loadTree();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

async function handleDelete(node: OrgTreeNode) {
  const hint =
    node.type === "ORG"
      ? "删除后不可恢复；院区未清空时无法删除。"
      : node.type === "CAMPUS"
        ? "删除后其下科室、员工与业务数据将不可见。"
        : "删除后其下级科室将自动提升为顶级科室。";
  try {
    await ElMessageBox.confirm(
      `确认删除${typeLabel(node.type)}「${node.name}」？${hint}`,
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
    if (node.type === "ORG") {
      await deleteOrg(node.id);
    } else if (node.type === "CAMPUS") {
      await deleteHospital(node.id);
    } else {
      await deleteDept(node.id);
    }
    message(`${typeLabel(node.type)}已删除`, { type: "success" });
    selectedId.value = selection.value?.parent?.id;
    await loadTree();
  } catch (error) {
    message(errorText(error), { type: "error" });
  }
}

function canToggle(node: OrgTreeNode) {
  return node.type === "DEPT" ? canSaveDept : canSaveOrg;
}

function canRemove(node: OrgTreeNode) {
  return node.type === "DEPT" ? canDeleteDept : canDeleteOrg;
}

onMounted(async () => {
  await loadTree(false);
});
</script>

<template>
  <div class="page">
    <el-card v-loading="loading" class="page-card org-card">
      <div class="org-layout">
        <aside class="org-tree">
          <div class="org-tree__header">
            <div class="org-tree__title">
              <span>组织机构</span>
              <span class="org-tree__summary">
                {{ stats.orgCount }} 家医院 · {{ stats.campusCount }} 个院区 ·
                {{ stats.deptCount }} 个科室
              </span>
            </div>
            <el-button
              v-if="canSaveOrg"
              type="primary"
              @click="handleCreateOrg"
            >
              新增医院
            </el-button>
          </div>
          <el-input
            v-model="inputKeyword"
            class="org-tree__search"
            placeholder="搜索名称或编码"
            clearable
          />
          <el-tree
            :data="filteredTree"
            node-key="id"
            :props="{ label: 'name', children: 'children' }"
            default-expand-all
            highlight-current
            :expand-on-click-node="false"
            :current-node-key="selectedId"
            class="org-tree__body"
            @node-click="handleNodeClick"
          >
            <template #default="{ data }">
              <span class="org-node">
                <el-icon class="org-node__icon">
                  <component :is="nodeIcon(data.type)" />
                </el-icon>
                <span class="org-node__label">{{ data.name }}</span>
                <el-tag v-if="data.status === 0" size="small" type="info">
                  停用
                </el-tag>
              </span>
            </template>
          </el-tree>
        </aside>

        <section class="org-detail">
          <template v-if="selected">
            <header class="org-detail__header">
              <div class="org-detail__heading">
                <el-tag size="small" effect="plain">
                  {{ typeLabel(selected.type) }}
                </el-tag>
                <h2 class="org-detail__name">{{ selected.name }}</h2>
                <el-tag
                  :type="selected.status === 1 ? 'success' : 'info'"
                  size="small"
                >
                  {{ selected.status === 1 ? "启用" : "停用" }}
                </el-tag>
              </div>
              <div class="org-detail__actions">
                <el-button
                  v-if="selected.type === 'ORG' && canSaveOrg"
                  type="primary"
                  @click="handleEditOrg(selected)"
                >
                  编辑医院
                </el-button>
                <el-button
                  v-if="selected.type === 'ORG' && canSaveOrg"
                  type="primary"
                  plain
                  @click="handleCreateCampus(selected)"
                >
                  新增院区
                </el-button>
                <el-button
                  v-if="selected.type === 'CAMPUS' && canSaveDept"
                  type="primary"
                  @click="handleCreateDept(selected)"
                >
                  新增科室
                </el-button>
                <el-button
                  v-if="selected.type === 'DEPT' && canSaveDept"
                  type="primary"
                  plain
                  @click="handleCreateChildDept(selected)"
                >
                  新增下级科室
                </el-button>
                <el-button
                  v-if="selected.type === 'CAMPUS' && canSaveOrg"
                  @click="handleEditCampus(selected)"
                >
                  编辑院区
                </el-button>
                <el-button
                  v-if="selected.type === 'DEPT' && canSaveDept"
                  @click="handleEditDept(selected)"
                >
                  编辑科室
                </el-button>
                <el-button
                  v-if="canToggle(selected)"
                  @click="handleToggleStatus(selected)"
                >
                  {{ selected.status === 1 ? "停用" : "启用" }}
                </el-button>
                <el-button
                  v-if="canRemove(selected)"
                  type="danger"
                  plain
                  @click="handleDelete(selected)"
                >
                  删除
                </el-button>
              </div>
            </header>

            <el-descriptions :column="2" border class="org-detail__body">
              <el-descriptions-item
                v-if="selected.type === 'ORG'"
                label="医院 Logo"
              >
                <img
                  v-if="selected.logoUrl"
                  class="org-detail__logo"
                  :src="selected.logoUrl"
                  alt="医院 Logo"
                />
                <span v-else class="org-detail__muted"
                  >未上传（登录页回退默认 Logo）</span
                >
              </el-descriptions-item>
              <el-descriptions-item label="编码">{{
                selected.code
              }}</el-descriptions-item>
              <el-descriptions-item label="排序">
                {{ selected.sortOrder ?? 0 }}
              </el-descriptions-item>
              <el-descriptions-item
                v-if="selected.type === 'CAMPUS'"
                label="等级"
              >
                <BisDictTag
                  type-code="hospital_level"
                  :value="selected.level"
                />
              </el-descriptions-item>
              <el-descriptions-item
                v-if="selected.type === 'CAMPUS'"
                label="性质"
              >
                <BisDictTag
                  type-code="hospital_nature"
                  :value="selected.nature"
                />
              </el-descriptions-item>
              <el-descriptions-item
                v-if="selected.type === 'CAMPUS'"
                label="床位数"
              >
                {{ selected.bedCount ?? "—" }}
              </el-descriptions-item>
              <el-descriptions-item
                v-if="selected.type === 'DEPT'"
                label="科室类型"
              >
                <BisDictTag type-code="dept_type" :value="selected.deptType" />
              </el-descriptions-item>
              <el-descriptions-item
                v-if="selected.type === 'DEPT'"
                label="负责人"
              >
                {{ selected.leader || "—" }}
              </el-descriptions-item>
              <el-descriptions-item label="地址">
                {{ selected.address || "—" }}
              </el-descriptions-item>
              <el-descriptions-item label="联系电话">
                {{ selected.phone || "—" }}
              </el-descriptions-item>
              <el-descriptions-item label="上级机构">
                {{ selection?.parent?.name ?? "—" }}
              </el-descriptions-item>
              <el-descriptions-item label="备注" :span="2">
                {{ selected.remark || "—" }}
              </el-descriptions-item>
            </el-descriptions>
          </template>
          <el-empty v-else description="请选择左侧组织机构节点" />
        </section>
      </div>
    </el-card>

    <BisFormDialog
      ref="dialogRef"
      v-model="dialogVisible"
      :title="dialogTitle"
      :model="dialogModel"
      :rules="dialogRules"
      :loading="saving"
      @confirm="handleSave"
    >
      <template v-if="dialogKind === 'org'">
        <el-form-item label="医院编码" prop="code">
          <el-input
            v-model="orgForm.code"
            placeholder="如 SYY"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="医院名称" prop="name">
          <el-input
            v-model="orgForm.name"
            placeholder="请输入医院名称"
            maxlength="128"
          />
        </el-form-item>
        <el-form-item label="医院 Logo" prop="logoUrl">
          <div class="logo-field">
            <div class="logo-field__preview">
              <img v-if="logoPreview" :src="logoPreview" alt="医院 Logo 预览" />
              <span v-else>未上传，登录页显示默认 Logo</span>
            </div>
            <div class="logo-field__actions">
              <el-upload
                :auto-upload="false"
                :show-file-list="false"
                accept="image/png,image/jpeg,image/webp"
                :on-change="handleLogoChange"
              >
                <el-button>上传图片</el-button>
              </el-upload>
              <el-button
                v-if="logoPreview"
                link
                type="danger"
                @click="clearLogo"
              >
                清除
              </el-button>
            </div>
            <el-input
              v-model="orgForm.logoUrl"
              placeholder="或填写图片 URL（http/https）"
              maxlength="512"
            />
            <p class="logo-field__hint">
              支持 PNG/JPG/WEBP，不超过 2MB；同一医院下各院区共用此 Logo。
            </p>
          </div>
        </el-form-item>
        <el-form-item label="地址" prop="address">
          <el-input
            v-model="orgForm.address"
            placeholder="请输入地址"
            maxlength="255"
          />
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input
            v-model="orgForm.phone"
            placeholder="请输入联系电话"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="排序" prop="sortOrder">
          <el-input-number v-model="orgForm.sortOrder" :min="0" :max="999999" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="orgForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="orgForm.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>
      </template>

      <template v-else-if="dialogKind === 'campus'">
        <el-form-item label="院区编码" prop="code">
          <el-input
            v-model="campusForm.code"
            placeholder="如 SYY-ZY"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="院区名称" prop="name">
          <el-input
            v-model="campusForm.name"
            placeholder="请输入院区名称"
            maxlength="128"
          />
        </el-form-item>
        <el-form-item label="等级" prop="level">
          <BisDictSelect
            v-model="campusForm.level"
            type-code="hospital_level"
            placeholder="请选择医院等级"
          />
        </el-form-item>
        <el-form-item label="性质" prop="nature">
          <BisDictSelect
            v-model="campusForm.nature"
            type-code="hospital_nature"
            placeholder="请选择医院性质"
          />
        </el-form-item>
        <el-form-item label="地址" prop="address">
          <el-input
            v-model="campusForm.address"
            placeholder="请输入地址"
            maxlength="255"
          />
        </el-form-item>
        <el-form-item label="联系电话" prop="phone">
          <el-input
            v-model="campusForm.phone"
            placeholder="请输入联系电话"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="床位数" prop="bedCount">
          <el-input-number
            v-model="campusForm.bedCount"
            :min="0"
            :max="999999"
          />
        </el-form-item>
        <el-form-item label="排序" prop="sortOrder">
          <el-input-number
            v-model="campusForm.sortOrder"
            :min="0"
            :max="999999"
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="campusForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="campusForm.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>
      </template>

      <template v-else>
        <el-form-item label="所属院区">
          <el-input :model-value="selectedCampus?.name ?? ''" disabled />
        </el-form-item>
        <el-form-item label="科室编码" prop="code">
          <el-input
            v-model="deptForm.code"
            placeholder="如 D001"
            maxlength="32"
          />
        </el-form-item>
        <el-form-item label="科室名称" prop="name">
          <el-input
            v-model="deptForm.name"
            placeholder="请输入科室名称"
            maxlength="128"
          />
        </el-form-item>
        <el-form-item label="科室类型" prop="type">
          <BisDictSelect
            v-model="deptForm.type"
            type-code="dept_type"
            placeholder="请选择科室类型"
          />
        </el-form-item>
        <el-form-item label="上级科室" prop="parentId">
          <el-tree-select
            v-model="deptForm.parentId"
            :data="deptParentOptions"
            node-key="id"
            :props="{ label: 'name', children: 'children' }"
            check-strictly
            default-expand-all
            clearable
            placeholder="不选则为顶级科室"
          />
        </el-form-item>
        <el-form-item label="负责人" prop="leader">
          <el-input
            v-model="deptForm.leader"
            placeholder="请输入负责人"
            maxlength="64"
          />
        </el-form-item>
        <el-form-item label="排序" prop="sortOrder">
          <el-input-number
            v-model="deptForm.sortOrder"
            :min="0"
            :max="999999"
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="deptForm.status">
            <el-radio :value="1">启用</el-radio>
            <el-radio :value="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="deptForm.remark"
            type="textarea"
            :rows="2"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>
      </template>
    </BisFormDialog>
  </div>
</template>

<style lang="scss" scoped>
.org-card {
  :deep(.el-card__body) {
    padding: 0;
  }
}

.org-layout {
  display: flex;
  min-height: 620px;
}

.org-tree {
  display: flex;
  flex: 0 0 340px;
  flex-direction: column;
  padding: 16px;
  border-right: 1px solid var(--el-border-color-lighter);

  &__header {
    display: flex;
    gap: 8px;
    align-items: flex-start;
    justify-content: space-between;
  }

  &__title {
    display: flex;
    flex-direction: column;
    gap: 4px;
  }

  &__summary {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  &__search {
    margin: 12px 0 8px;
  }

  &__body {
    flex: 1;
    overflow: auto;
  }
}

.org-node {
  display: flex;
  gap: 6px;
  align-items: center;

  &__icon {
    color: var(--el-color-primary);
  }

  &__label {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.org-detail {
  flex: 1;
  min-width: 0;
  padding: 20px;

  &__header {
    display: flex;
    flex-wrap: wrap;
    gap: 12px;
    align-items: center;
    justify-content: space-between;
    padding-bottom: 16px;
    margin-bottom: 16px;
    border-bottom: 1px solid var(--el-border-color-lighter);
  }

  &__heading {
    display: flex;
    gap: 10px;
    align-items: center;
  }

  &__name {
    margin: 0;
    font-size: 20px;
    font-weight: 600;
  }

  &__actions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  &__logo {
    max-width: 200px;
    max-height: 56px;
    object-fit: contain;
  }

  &__muted {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.logo-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;

  &__preview {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    height: 72px;
    overflow: hidden;
    background-color: var(--el-fill-color-lighter);
    border: 1px dashed var(--el-border-color);
    border-radius: 8px;

    img {
      max-width: 240px;
      max-height: 56px;
      object-fit: contain;
    }

    span {
      font-size: 12px;
      color: var(--el-text-color-secondary);
    }
  }

  &__actions {
    display: flex;
    gap: 8px;
    align-items: center;
  }

  &__hint {
    margin: 0;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}
</style>
