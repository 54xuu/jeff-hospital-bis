<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import BisFormDialog from "@/components/BisFormDialog/index.vue";
import {
  getFlowDefinitions,
  saveFlowDefinition,
  type DefinitionForm,
  type FlowDefinition
} from "@/api/modules/flow";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({ name: "FlowDefinition" });

const canSave = hasPerms("flow:definition:save");
const columns: Array<BisTableColumn> = [
  { prop: "name", label: "流程名称", minWidth: 180 },
  { prop: "bizType", label: "业务类型", width: 160 },
  { prop: "status", label: "状态", width: 90, slot: "status" },
  { prop: "nodes", label: "节点", minWidth: 260, slot: "nodes" },
  {
    prop: "operation",
    label: "操作",
    width: 100,
    fixed: "right",
    slot: "operation"
  }
];

const list = ref<Array<FlowDefinition>>([]);
const loading = ref(false);
const dialogVisible = ref(false);
const saving = ref(false);
const formRef = ref();
const form = reactive<DefinitionForm>({
  bizType: "",
  name: "",
  status: 1,
  remark: "",
  nodes: [
    {
      seqNo: 1,
      name: "科室审核",
      approveMode: "ANY",
      approverType: "ROLE",
      approverValue: ""
    }
  ]
});

const rules = {
  bizType: [{ required: true, message: "请填写业务类型", trigger: "blur" }],
  name: [{ required: true, message: "请填写流程名称", trigger: "blur" }]
};

async function loadData() {
  loading.value = true;
  try {
    list.value = await getFlowDefinitions();
  } catch (error) {
    message((error as Error)?.message || "加载流程定义失败", { type: "error" });
  } finally {
    loading.value = false;
  }
}

function openEdit(row?: FlowDefinition) {
  if (row) {
    form.bizType = row.bizType;
    form.name = row.name;
    form.status = row.status;
    form.remark = row.remark ?? "";
    form.nodes = row.nodes.map(node => ({
      seqNo: node.seqNo,
      name: node.name,
      approveMode: node.approveMode,
      approverType: node.approverType,
      approverValue: node.approverValue,
      allowSelfApprove: node.allowSelfApprove
    }));
  } else {
    form.bizType = "";
    form.name = "";
    form.status = 1;
    form.remark = "";
    form.nodes = [
      {
        seqNo: 1,
        name: "科室审核",
        approveMode: "ANY",
        approverType: "ROLE",
        approverValue: ""
      }
    ];
  }
  dialogVisible.value = true;
}

function addNode() {
  const nextSeq = form.nodes.length
    ? Math.max(...form.nodes.map(node => node.seqNo)) + 1
    : 1;
  form.nodes.push({
    seqNo: nextSeq,
    name: `第 ${nextSeq} 级审核`,
    approveMode: "ANY",
    approverType: "ROLE",
    approverValue: ""
  });
}

function removeNode(index: number) {
  form.nodes.splice(index, 1);
  form.nodes.forEach((node, i) => (node.seqNo = i + 1));
}

async function handleSave() {
  await formRef.value?.validate();
  if (!form.nodes.length) {
    message("至少需要一个节点", { type: "warning" });
    return;
  }
  if (form.nodes.some(node => !node.approverValue.trim())) {
    message("每个节点都要填写审核人（角色编码或用户 ID）", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    await saveFlowDefinition({ ...form, status: form.status ?? 1 });
    dialogVisible.value = false;
    message("流程定义已保存", { type: "success" });
    await loadData();
  } catch (error) {
    message((error as Error)?.message || "保存失败", { type: "error" });
  } finally {
    saving.value = false;
  }
}

onMounted(loadData);
</script>

<template>
  <div class="flow-page">
    <BisPageHeader
      title="流程定义"
      description="按业务类型配置审核节点；节点按顺序执行，任一或全部通过可配置。基础系统不内置具体业务审批，业务模块接入后在此配置。"
    />
    <el-card shadow="never">
      <div class="toolbar">
        <el-button @click="loadData">刷新</el-button>
        <el-button v-if="canSave" type="primary" @click="openEdit()"
          >新增流程</el-button
        >
      </div>
      <el-alert
        v-if="!loading && !list.length"
        type="info"
        :closable="false"
        show-icon
        title="暂无流程定义"
        description="业务模块实现 FlowBizHandler 并确定业务类型后，在这里新增对应流程定义即可接入通用审核引擎。"
      />
      <BisDataTable
        :data="list"
        :columns="columns"
        :loading="loading"
        :show-pagination="false"
      >
        <template #status="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">{{
            row.status === 1 ? "启用" : "停用"
          }}</el-tag>
        </template>
        <template #nodes="{ row }">
          {{
            row.nodes
              .map(
                (node: any) =>
                  `${node.seqNo}.${node.name}(${node.approverType}:${node.approverValue})`
              )
              .join(" → ")
          }}
        </template>
        <template #operation="{ row }">
          <el-button
            v-if="canSave"
            link
            type="primary"
            @click="openEdit(row as FlowDefinition)"
            >编辑</el-button
          >
        </template>
      </BisDataTable>
    </el-card>

    <BisFormDialog
      ref="formRef"
      v-model="dialogVisible"
      title="流程定义"
      width="760px"
      :model="form"
      :rules="rules"
      :loading="saving"
      @confirm="handleSave"
    >
      <el-form-item label="业务类型" prop="bizType">
        <el-input
          v-model="form.bizType"
          placeholder="如 business_type"
          maxlength="64"
        />
      </el-form-item>
      <el-form-item label="流程名称" prop="name">
        <el-input v-model="form.name" maxlength="128" />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch
          v-model="form.status"
          :active-value="1"
          :inactive-value="0"
        />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" maxlength="255" />
      </el-form-item>
      <el-divider content-position="left">审核节点</el-divider>
      <div v-for="(node, index) in form.nodes" :key="index" class="node-row">
        <span class="seq">{{ node.seqNo }}</span>
        <el-input
          v-model="node.name"
          placeholder="节点名称"
          style="width: 160px"
        />
        <el-select v-model="node.approveMode" style="width: 110px">
          <el-option label="任一通过" value="ANY" />
          <el-option label="全部通过" value="ALL" />
        </el-select>
        <el-select v-model="node.approverType" style="width: 110px">
          <el-option label="角色" value="ROLE" />
          <el-option label="用户 ID" value="USER" />
        </el-select>
        <el-input
          v-model="node.approverValue"
          placeholder="角色编码或用户 ID"
          style="width: 180px"
        />
        <el-checkbox v-model="node.allowSelfApprove">可自审</el-checkbox>
        <el-button
          link
          type="danger"
          :disabled="form.nodes.length === 1"
          @click="removeNode(index)"
          >删除</el-button
        >
      </div>
      <el-button class="add-node" @click="addNode">添加节点</el-button>
    </BisFormDialog>
  </div>
</template>

<style scoped>
.flow-page {
  padding: 16px;
}

.toolbar {
  display: flex;
  gap: 8px;
  justify-content: flex-end;
  margin-bottom: 8px;
}

.node-row {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}

.seq {
  width: 20px;
  color: var(--el-text-color-secondary);
  text-align: center;
}

.add-node {
  margin-top: 4px;
}
</style>
