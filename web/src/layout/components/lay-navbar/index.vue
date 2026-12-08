<script setup lang="ts">
import { useNav } from "@/layout/hooks/useNav";
import LaySearch from "../lay-search/index.vue";
import LayNavMix from "../lay-sidebar/NavMix.vue";
import { useTranslationLang } from "@/layout/hooks/useTranslationLang";
import LaySidebarFullScreen from "../lay-sidebar/components/SidebarFullScreen.vue";
import LaySidebarBreadCrumb from "../lay-sidebar/components/SidebarBreadCrumb.vue";
import LaySidebarTopCollapse from "../lay-sidebar/components/SidebarTopCollapse.vue";

import LogoutCircleRLine from "~icons/ri/logout-circle-r-line";
import LockLine from "~icons/ri/lock-line";
import UserLine from "~icons/ri/user-line";
import Setting from "~icons/ri/settings-3-line";

const {
  layout,
  device,
  logout,
  goProfile,
  goChangePassword,
  onPanel,
  pureApp,
  username,
  deptName,
  orgCampusText,
  avatarText,
  toggleSideBar
} = useNav();

const { t } = useTranslationLang();
</script>

<template>
  <div class="navbar bg-white shadow-xs shadow-[rgba(0,21,41,0.08)]">
    <LaySidebarTopCollapse
      v-if="device === 'mobile'"
      class="hamburger-container"
      :is-active="pureApp.sidebar.opened"
      @toggleClick="toggleSideBar"
    />

    <LaySidebarBreadCrumb
      v-if="layout !== 'mix' && device !== 'mobile'"
      class="breadcrumb-container"
    />

    <LayNavMix v-if="layout === 'mix'" />

    <div v-if="layout === 'vertical'" class="vertical-header-right">
      <!-- 菜单搜索 -->
      <LaySearch id="header-search" />
      <!-- 全屏 -->
      <LaySidebarFullScreen id="full-screen" />
      <!-- 退出登录 -->
      <el-dropdown trigger="click">
        <span class="el-dropdown-link navbar-bg-hover select-none">
          <span class="avatar-text">{{ avatarText }}</span>
          <span class="user-meta">
            <span v-if="username" class="user-meta__name">{{ username }}</span>
            <span v-if="orgCampusText" class="user-meta__org">{{
              orgCampusText
            }}</span>
            <span v-if="deptName" class="user-meta__dept">{{ deptName }}</span>
          </span>
        </span>
        <template #dropdown>
          <el-dropdown-menu class="logout">
            <el-dropdown-item @click="goProfile">
              <IconifyIconOffline :icon="UserLine" style="margin: 5px" />
              个人中心
            </el-dropdown-item>
            <el-dropdown-item @click="goChangePassword">
              <IconifyIconOffline :icon="LockLine" style="margin: 5px" />
              修改密码
            </el-dropdown-item>
            <el-dropdown-item @click="logout">
              <IconifyIconOffline
                :icon="LogoutCircleRLine"
                style="margin: 5px"
              />
              {{ t("buttons.pureLoginOut") }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <span
        class="set-icon navbar-bg-hover hover:[&>svg]:animate-scale-bounce"
        :title="t('buttons.pureOpenSystemSet')"
        @click="onPanel"
      >
        <IconifyIconOffline :icon="Setting" />
      </span>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.navbar {
  width: 100%;
  height: 48px;
  overflow: hidden;

  .hamburger-container {
    float: left;
    height: 100%;
    line-height: 48px;
    cursor: pointer;
  }

  .vertical-header-right {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    min-width: 280px;
    height: 48px;
    color: #000000d9;

    .el-dropdown-link {
      display: flex;
      gap: 8px;
      align-items: center;
      height: 48px;
      padding: 0 10px;
      color: #000000d9;
      cursor: pointer;
    }
  }

  .breadcrumb-container {
    float: left;
    margin-left: 16px;
  }
}

.translation {
  :deep(.el-dropdown-menu__item) {
    padding: 5px 40px;
  }

  .check-zh {
    position: absolute;
    left: 20px;
  }

  .check-en {
    position: absolute;
    left: 20px;
  }
}

.avatar-text {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  font-size: 12px;
  font-weight: 600;
  color: var(--el-color-white);
  background: var(--el-color-primary);
  border-radius: 50%;
}

.user-meta {
  display: flex;
  gap: 6px;
  align-items: baseline;
  font-size: 14px;
  line-height: 1;
  white-space: nowrap;

  &__name {
    font-weight: 500;
  }

  &__org,
  &__dept {
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }
}

.logout {
  width: 120px;

  :deep(.el-dropdown-menu__item) {
    display: inline-flex;
    flex-wrap: wrap;
    min-width: 100%;
  }
}
</style>
