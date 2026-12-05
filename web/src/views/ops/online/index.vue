<script setup lang="ts">
import { onMounted, ref } from "vue";
import { ElMessageBox } from "element-plus";
import dayjs from "dayjs";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import BisDataTable, {
  type BisTableColumn
} from "@/components/BisDataTable/index.vue";
import {
  getOnlineUsers,
  kickOnlineUser,
  type OnlineUserItem
} from "@/api/modules/ops";
import { hasPerms } from "@/utils/auth";
import { message } from "@/utils/message";

defineOptions({ name: "OpsOnline" });

const canKick = hasPerms("system:online:list");
const columns: Array<BisTableColumn> = [
  { prop: "username", label: "用户名", width: 140 },
  { prop: "displayName", label: "显示名", width: 140 },
  { prop: "loginTime", label: "登录时间", width: 180, slot: "loginTime" },
  {
    prop: "sessionId",
    label: "会话 ID",
    minWidth: 260,
    showOverflowTooltip: true
  },
  {
    prop: "operation",
    label: "操作",
    width: 110,
    fixed: "right",
    slot: "operation"
  }
];
const list = ref<Array<OnlineUserItem>>([]);
const loading = ref(false);

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function loadData() {
  loading.value = true;
  try {
    list.value = await getOnlineUsers();
  } catch (error) {
    message((error as Error)?.message || "加载在线用户失败", { type: "error" });
  } finally {
    loading.value = false;
  }
}

async function kick(row: OnlineUserItem) {
  try {
    await ElMessageBox.confirm(
      `强制「${row.username}」下线？该用户下一次请求需要重新登录。`,
      "强制下线",
      {
        type: "warning"
      }
    );
    await kickOnlineUser(row.sessionId);
    message("已强制下线", { type: "success" });
    await loadData();
  } catch (error) {
    if (error !== "cancel")
      message((error as Error)?.message || "操作失败", { type: "error" });
  }
}

onMounted(loadData);
</script>

<template>
  <div class="ops-page">
    <BisPageHeader
      title="在线用户"
      description="当前有效的登录会话；强制下线后该用户下一次请求返回 401。"
    />
    <el-card shadow="never">
      <div class="toolbar">
        <el-button @click="loadData">刷新</el-button>
      </div>
      <BisDataTable
        :data="list"
        :columns="columns"
        :loading="loading"
        :show-pagination="false"
      >
        <template #loginTime="{ row }">{{
          formatTime(row.loginTime)
        }}</template>
        <template #operation="{ row }">
          <el-button
            v-if="canKick"
            link
            type="danger"
            @click="kick(row as OnlineUserItem)"
          >
            强制下线
          </el-button>
        </template>
      </BisDataTable>
    </el-card>
  </div>
</template>

<style scoped>
.ops-page {
  padding: 16px;
}

.toolbar {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 8px;
}
</style>
