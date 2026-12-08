<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import dayjs from "dayjs";
import { useUserStoreHook } from "@/store/modules/user";
import { allPerms, hasPerms } from "@/utils/auth";
import { getFlowTodo, type FlowTask } from "@/api/modules/flow";
import { getDeptTree, type DeptItem } from "@/api/modules/dept";
import { getStaffPage } from "@/api/modules/staff";
import { getPatientPage } from "@/api/modules/patient";
import { getProfile } from "@/api/modules/system";

import TaskLine from "~icons/ri/task-line";
import OrganizationChart from "~icons/ri/organization-chart";
import IdCardLine from "~icons/ri/id-card-line";
import UserThreeLine from "~icons/ri/user-3-line";
import OfficeBuilding from "~icons/ep/office-building";

defineOptions({
  name: "Welcome"
});

const router = useRouter();
const userStore = useUserStoreHook();

const displayName = computed(
  () => userStore.displayName || userStore.username || "-"
);
const avatarText = computed(
  () => displayName.value.trim().slice(0, 1).toUpperCase() || "U"
);
const roleText = computed(() => {
  if (userStore.permissions.includes(allPerms)) return "超级管理员";
  return userStore.roleCodes.length ? userStore.roleCodes.join("、") : "—";
});
const deptName = computed(() => userStore.deptName || "");
/** 当前机构：医院 · 院区（按员工档案科室推导）；超级管理员无归属时显示全部院区 */
const hospitalText = computed(() => {
  const campus =
    userStore.defaultHospitalName ||
    userStore.hospitals.find(item => item.id === userStore.defaultHospitalId)
      ?.name ||
    "";
  const org = userStore.orgName || "";
  if (org && campus) return `${org} · ${campus}`;
  if (campus || org) return campus || org;
  return userStore.permissions.includes(allPerms) ? "全部院区" : "未授权";
});

const lastLoginAt = ref("");
const lastLoginText = computed(() =>
  lastLoginAt.value ? dayjs(lastLoginAt.value).format("YYYY-MM-DD HH:mm") : "—"
);

/** 统计卡：无权限不渲染；请求失败显示“—” */
const todoCount = ref<number | null>(null);
const deptCount = ref<number | null>(null);
const staffCount = ref<number | null>(null);
const patientCount = ref<number | null>(null);

const canFlow = computed(() => hasPerms("flow:todo:list"));
const canDept = computed(() => hasPerms("dept:list"));
const canStaff = computed(() => hasPerms("staff:list"));
const canPatient = computed(() => hasPerms("patient:list"));

/** 统计口径：当前院区；超级管理员未选院区时不传，按全院统计 */
const hospitalParam = computed(() => userStore.defaultHospitalId || undefined);

const stats = computed(() =>
  [
    {
      key: "todo",
      label: "我的待办",
      value: todoCount.value,
      hint: "待处理流程",
      icon: TaskLine,
      path: "/flow/center",
      visible: canFlow.value
    },
    {
      key: "dept",
      label: "科室",
      value: deptCount.value,
      hint: "当前院区科室数",
      icon: OrganizationChart,
      path: "/base/dept",
      visible: canDept.value
    },
    {
      key: "staff",
      label: "员工",
      value: staffCount.value,
      hint: "当前院区在职员工",
      icon: IdCardLine,
      path: "/base/staff",
      visible: canStaff.value
    },
    {
      key: "patient",
      label: "患者",
      value: patientCount.value,
      hint: "当前院区患者档案",
      icon: UserThreeLine,
      path: "/base/patient",
      visible: canPatient.value
    }
  ].filter(item => item.visible)
);

/** 待办预览 */
const todoList = ref<Array<FlowTask>>([]);
const todoLoading = ref(false);

/** 快捷入口：只展示当前用户有权限访问的菜单 */
const entries = computed(() =>
  [
    {
      title: "患者管理",
      path: "/base/patient",
      permission: "patient:list",
      icon: UserThreeLine
    },
    {
      title: "科室管理",
      path: "/base/dept",
      permission: "dept:list",
      icon: OrganizationChart
    },
    {
      title: "员工管理",
      path: "/base/staff",
      permission: "staff:list",
      icon: IdCardLine
    },
    {
      title: "医院管理",
      path: "/base/hospital",
      permission: "hospital:list",
      icon: OfficeBuilding
    },
    {
      title: "我的流程",
      path: "/flow/center",
      permission: "flow:todo:list",
      icon: TaskLine
    }
  ].filter(item => hasPerms(item.permission))
);

/** 科室树递归计数 */
function countDepts(nodes: Array<DeptItem>): number {
  return nodes.reduce(
    (total, node) => total + 1 + countDepts(node.children ?? []),
    0
  );
}

function formatTime(value?: string) {
  return value ? dayjs(value).format("MM-DD HH:mm") : "—";
}

onMounted(async () => {
  getProfile()
    .then(profile => {
      lastLoginAt.value = profile.lastLoginAt ?? "";
    })
    .catch(() => undefined);

  if (canFlow.value) {
    todoLoading.value = true;
    getFlowTodo({ pageNo: 1, pageSize: 5 })
      .then(page => {
        todoCount.value = page.total;
        todoList.value = page.list;
      })
      .catch(() => {
        todoCount.value = null;
      })
      .finally(() => {
        todoLoading.value = false;
      });
  }
  if (canDept.value) {
    getDeptTree({ hospitalId: hospitalParam.value })
      .then(tree => {
        deptCount.value = countDepts(tree);
      })
      .catch(() => {
        deptCount.value = null;
      });
  }
  if (canStaff.value) {
    getStaffPage({ pageNo: 1, pageSize: 1, hospitalId: hospitalParam.value })
      .then(page => {
        staffCount.value = page.total;
      })
      .catch(() => {
        staffCount.value = null;
      });
  }
  if (canPatient.value) {
    getPatientPage({ pageNo: 1, pageSize: 1, hospitalId: hospitalParam.value })
      .then(page => {
        patientCount.value = page.total;
      })
      .catch(() => {
        patientCount.value = null;
      });
  }
});
</script>

<template>
  <div class="page">
    <!-- 欢迎条：当前用户、科室、院区与最近登录 -->
    <section class="welcome">
      <span class="welcome__avatar">{{ avatarText }}</span>
      <div class="welcome__main">
        <p class="welcome__title">你好，{{ displayName }}</p>
        <p class="welcome__meta">
          <span>{{ roleText }}</span>
          <span v-if="deptName" class="welcome__divider">·</span>
          <span v-if="deptName">{{ deptName }}</span>
          <span class="welcome__divider">·</span>
          <span>当前机构：{{ hospitalText }}</span>
        </p>
      </div>
      <p class="welcome__login">最近登录：{{ lastLoginText }}</p>
    </section>

    <!-- 统计卡：等高网格，无权限不显示 -->
    <section v-if="stats.length" class="stat-grid">
      <button
        v-for="item in stats"
        :key="item.key"
        class="stat-card"
        type="button"
        @click="router.push(item.path)"
      >
        <span class="stat-card__icon">
          <IconifyIconOffline :icon="item.icon" />
        </span>
        <span class="stat-card__body">
          <span class="stat-card__label">{{ item.label }}</span>
          <span class="stat-card__value">{{ item.value ?? "—" }}</span>
          <span class="stat-card__hint">{{ item.hint }}</span>
        </span>
      </button>
    </section>

    <div class="content-grid">
      <!-- 待办预览 -->
      <el-card v-if="canFlow" class="panel" shadow="never">
        <template #header>
          <div class="panel__header">
            <span class="panel__title">待办流程</span>
            <el-button link type="primary" @click="router.push('/flow/center')">
              查看全部
            </el-button>
          </div>
        </template>
        <el-skeleton v-if="todoLoading" :rows="3" animated />
        <template v-else>
          <ul v-if="todoList.length" class="todo-list">
            <li
              v-for="item in todoList"
              :key="item.id"
              class="todo-item"
              @click="router.push('/flow/center')"
            >
              <span class="todo-item__title">{{
                item.title || "未命名单据"
              }}</span>
              <span class="todo-item__meta">
                {{ item.nodeName }} · {{ item.initiatorName || "—" }} ·
                {{ formatTime(item.submitTime) }}
              </span>
            </li>
          </ul>
          <el-empty v-else :image-size="72" description="暂无待办" />
        </template>
      </el-card>

      <!-- 快捷入口 -->
      <el-card v-if="entries.length" class="panel" shadow="never">
        <template #header>
          <span class="panel__title">快捷入口</span>
        </template>
        <div class="entry-grid">
          <button
            v-for="item in entries"
            :key="item.path"
            class="entry"
            type="button"
            @click="router.push(item.path)"
          >
            <span class="entry__icon">
              <IconifyIconOffline :icon="item.icon" />
            </span>
            <span class="entry__title">{{ item.title }}</span>
          </button>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.welcome {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: center;
  padding: 20px 24px;
  background-color: var(--el-color-primary-light-9);
  border: 1px solid var(--el-color-primary-light-8);
  border-radius: 10px;

  &__avatar {
    display: inline-flex;
    flex: none;
    align-items: center;
    justify-content: center;
    width: 44px;
    height: 44px;
    font-size: 18px;
    font-weight: 600;
    color: var(--el-color-white);
    background-color: var(--el-color-primary);
    border-radius: 50%;
  }

  &__main {
    flex: 1 1 320px;
    min-width: 0;
  }

  &__title {
    margin: 0;
    font-size: 18px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  &__meta {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    margin: 6px 0 0;
    font-size: 13px;
    color: var(--el-text-color-regular);
  }

  &__divider {
    color: var(--el-text-color-placeholder);
  }

  &__login {
    margin: 0;
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }
}

/* 统计卡：同一行等高，卡片内容左右排列 */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
  margin-top: 16px;
}

.stat-card {
  display: flex;
  gap: 14px;
  align-items: center;
  padding: 18px 20px;
  font: inherit;
  text-align: left;
  cursor: pointer;
  background-color: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  transition: border-color var(--el-transition-duration);

  &:hover {
    border-color: var(--el-color-primary);
  }

  &__icon {
    display: inline-flex;
    flex: none;
    align-items: center;
    justify-content: center;
    width: 42px;
    height: 42px;
    font-size: 20px;
    color: var(--el-color-primary);
    background-color: var(--el-color-primary-light-9);
    border-radius: 10px;
  }

  &__body {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }

  &__label {
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }

  &__value {
    font-size: 24px;
    font-weight: 600;
    line-height: 1.2;
    color: var(--el-text-color-primary);
  }

  &__hint {
    font-size: 12px;
    color: var(--el-text-color-placeholder);
  }
}

.content-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(360px, 1fr));
  gap: 16px;
  align-items: start;
  margin-top: 16px;
}

.panel {
  border-radius: 10px;

  &__header {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  &__title {
    font-size: 15px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }
}

.todo-list {
  padding: 0;
  margin: 0;
  list-style: none;
}

.todo-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 0;
  cursor: pointer;
  border-bottom: 1px solid var(--el-border-color-lighter);

  &:last-child {
    border-bottom: none;
  }

  &__title {
    font-size: 14px;
    color: var(--el-text-color-primary);
  }

  &__meta {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.entry-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(120px, 1fr));
  gap: 12px;
}

.entry {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: center;
  padding: 16px 8px;
  font: inherit;
  cursor: pointer;
  background-color: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 10px;
  transition: border-color var(--el-transition-duration);

  &:hover {
    border-color: var(--el-color-primary);
  }

  &__icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    font-size: 18px;
    color: var(--el-color-primary);
    background-color: var(--el-color-primary-light-9);
    border-radius: 8px;
  }

  &__title {
    font-size: 13px;
    color: var(--el-text-color-primary);
  }
}
</style>
