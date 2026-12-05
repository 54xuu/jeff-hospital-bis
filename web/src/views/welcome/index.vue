<script setup lang="ts">
import { computed } from "vue";
import { useRouter } from "vue-router";
import BisPageHeader from "@/components/BisPageHeader/index.vue";
import { useUserStoreHook } from "@/store/modules/user";
import { allPerms, hasPerms } from "@/utils/auth";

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
  // 超级管理员不绑定医院，服务端视为不限范围
  return userStore.permissions.includes(allPerms)
    ? "全部医院（超级管理员）"
    : "未授权";
});

/** 快捷入口：只展示当前用户有权限访问的菜单 */
const entries = computed(() =>
  [
    {
      title: "医院管理",
      description: "医院主数据",
      path: "/hospital/index",
      permission: "hospital:list"
    },
    {
      title: "科室管理",
      description: "科室树维护",
      path: "/dept/index",
      permission: "dept:list"
    },
    {
      title: "患者管理",
      description: "患者主数据",
      path: "/patient/index",
      permission: "patient:list"
    },
    {
      title: "用户管理",
      description: "账号与授权医院",
      path: "/system/user",
      permission: "system:user:list"
    },
    {
      title: "角色管理",
      description: "角色与权限码",
      path: "/system/role",
      permission: "system:role:list"
    },
    {
      title: "审计日志",
      description: "关键操作留痕",
      path: "/system/audit",
      permission: "system:audit:list"
    }
  ].filter(item => hasPerms(item.permission))
);
</script>

<template>
  <div class="page">
    <BisPageHeader title="首页" description="医院基础信息系统（BIS）" />
    <el-card class="page-card">
      <el-descriptions :column="1" border>
        <el-descriptions-item label="当前用户">
          {{ displayName }}（{{ userStore.username || "-" }}）
        </el-descriptions-item>
        <el-descriptions-item label="角色">
          {{ roleText }}
        </el-descriptions-item>
        <el-descriptions-item label="授权医院">
          {{ hospitalText }}
        </el-descriptions-item>
      </el-descriptions>
    </el-card>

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
  </div>
</template>

<style lang="scss" scoped>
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
</style>
