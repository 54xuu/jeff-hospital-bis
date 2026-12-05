<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import { useUserStoreHook } from "@/store/modules/user";
import { allPerms, hasPerms } from "@/utils/auth";
import { getFlowTodo } from "@/api/modules/flow";
import { http } from "@/api/http";

defineOptions({
  name: "Welcome"
});

const router = useRouter();
const userStore = useUserStoreHook();

const displayName = computed(
  () => userStore.displayName || userStore.username || "-"
);
const roleText = computed(() =>
  userStore.roleCodes.length ? userStore.roleCodes.join("、") : "—"
);
const hospitalText = computed(() => {
  if (userStore.hospitals.length) {
    return userStore.hospitals.map(item => item.name).join("、");
  }
  return userStore.permissions.includes(allPerms)
    ? "全部医院（超级管理员）"
    : "未授权";
});

/** 待办数量：没有流程权限时不请求 */
const todoCount = ref<number | null>(null);
const systemInfo = ref<{
  store?: string;
  schemaVersion?: string;
  database?: string;
  redis?: string;
} | null>(null);

/** 快捷入口：只展示当前用户有权限访问的菜单 */
const entries = computed(() =>
  [
    {
      title: "患者管理",
      description: "患者主数据与档案",
      path: "/base/patient",
      permission: "patient:list"
    },
    {
      title: "医院管理",
      description: "医院主数据",
      path: "/base/hospital",
      permission: "hospital:list"
    },
    {
      title: "科室管理",
      description: "科室树维护",
      path: "/base/dept",
      permission: "dept:list"
    },
    {
      title: "员工管理",
      description: "院内职工档案",
      path: "/base/staff",
      permission: "staff:list"
    },
    {
      title: "我的流程",
      description: "待办与已办",
      path: "/flow/center",
      permission: "flow:todo:list"
    },
    {
      title: "检验报告",
      description: "录入与提交审核",
      path: "/lab/report",
      permission: "lab:report:list"
    },
    {
      title: "用户管理",
      description: "账号与授权医院",
      path: "/system/user",
      permission: "system:user:list"
    },
    {
      title: "审计日志",
      description: "关键操作留痕",
      path: "/system/audit",
      permission: "system:audit:list"
    }
  ].filter(item => hasPerms(item.permission))
);

function statusDot(value?: string) {
  return value === "UP" ? "success" : "danger";
}

onMounted(async () => {
  if (hasPerms("flow:todo:list")) {
    try {
      const page = await getFlowTodo({ pageNo: 1, pageSize: 1 });
      todoCount.value = page.total;
    } catch {
      todoCount.value = null;
    }
  }
  try {
    systemInfo.value = await http.get("/api/health/details");
  } catch {
    systemInfo.value = null;
  }
});
</script>

<template>
  <div class="page">
    <BisPageHeader title="工作台" description="待办、快捷入口与系统状态" />

    <el-row :gutter="16">
      <el-col :xs="24" :md="8">
        <el-card class="page-card stat-card" shadow="never">
          <div class="stat-card__label">我的待办</div>
          <div class="stat-card__value">{{ todoCount ?? "—" }}</div>
          <el-button
            v-if="hasPerms('flow:todo:list')"
            link
            type="primary"
            @click="router.push('/flow/center')"
          >
            去处理
          </el-button>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card class="page-card stat-card" shadow="never">
          <div class="stat-card__label">当前用户</div>
          <div class="stat-card__value stat-card__value--text">
            {{ displayName }}
          </div>
          <div class="stat-card__hint">
            {{ userStore.username }} · {{ roleText }}
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="8">
        <el-card class="page-card stat-card" shadow="never">
          <div class="stat-card__label">授权医院</div>
          <div class="stat-card__value stat-card__value--text">
            {{ hospitalText }}
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card v-if="entries.length" class="page-card">
      <template #header>快捷入口</template>
      <el-row :gutter="16">
        <el-col
          v-for="item in entries"
          :key="item.path"
          :xs="24"
          :sm="12"
          :md="8"
          :lg="6"
        >
          <button class="entry" type="button" @click="router.push(item.path)">
            <span class="entry__title">{{ item.title }}</span>
            <span class="entry__desc">{{ item.description }}</span>
          </button>
        </el-col>
      </el-row>
    </el-card>

    <el-card class="page-card">
      <template #header>系统信息</template>
      <div v-if="systemInfo" class="sys-info">
        <span
          >存储：<el-tag size="small">{{ systemInfo.store }}</el-tag></span
        >
        <span>
          数据库：<el-tag size="small" :type="statusDot(systemInfo.database)">{{
            systemInfo.database
          }}</el-tag>
        </span>
        <span v-if="systemInfo.redis">
          Redis：<el-tag size="small" :type="statusDot(systemInfo.redis)">{{
            systemInfo.redis
          }}</el-tag>
        </span>
        <span>迁移版本：V{{ systemInfo.schemaVersion }}</span>
      </div>
      <el-text v-else type="info" size="small"
        >健康检查不可用（仅登录用户可见）</el-text
      >
    </el-card>
  </div>
</template>

<style lang="scss" scoped>
.stat-card {
  &__label {
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }

  &__value {
    margin: 8px 0;
    font-size: 30px;
    font-weight: 600;
    color: var(--el-color-primary);

    &--text {
      font-size: 18px;
      color: var(--el-text-color-primary);
    }
  }

  &__hint {
    font-size: 13px;
    color: var(--el-text-color-secondary);
  }
}

.entry {
  display: flex;
  flex-direction: column;
  gap: 4px;
  width: 100%;
  padding: 16px;
  margin-bottom: 16px;
  font: inherit;
  text-align: left;
  cursor: pointer;
  background-color: var(--el-bg-color);
  border: 1px solid var(--el-border-color-light);
  border-radius: 8px;
  transition: border-color var(--el-transition-duration);

  &:hover {
    border-color: var(--el-color-primary);
  }

  &__title {
    font-size: 15px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  &__desc {
    font-size: 13px;
    color: var(--el-text-color-regular);
  }
}

.sys-info {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  font-size: 14px;
  color: var(--el-text-color-regular);
}
</style>
