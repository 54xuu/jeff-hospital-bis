<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute } from "vue-router";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { useUserStoreHook } from "@/store/modules/user";
import {
  changePassword,
  getProfile,
  updateProfile,
  type ProfileInfo
} from "@/api/modules/system";

defineOptions({
  name: "SystemProfile"
});

const route = useRoute();
const userStore = useUserStoreHook();
const profile = ref<ProfileInfo | null>(null);
const loading = ref(false);
const saving = ref(false);
const changing = ref(false);
const forceMode = computed(() => route.query.forcePassword === "1");

const infoForm = reactive({
  displayName: "",
  phone: ""
});
const passwordForm = reactive({
  currentPassword: "",
  newPassword: "",
  confirmPassword: ""
});

function formatTime(value?: string) {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm:ss") : "—";
}

async function load() {
  loading.value = true;
  try {
    profile.value = await getProfile();
    infoForm.displayName = profile.value.displayName ?? "";
    infoForm.phone = profile.value.phone ?? "";
  } catch (error) {
    message((error as Error)?.message || "加载个人资料失败", { type: "error" });
  } finally {
    loading.value = false;
  }
}

async function saveInfo() {
  if (!infoForm.displayName.trim()) {
    message("显示名不能为空", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    profile.value = await updateProfile({
      displayName: infoForm.displayName.trim(),
      phone: infoForm.phone.trim() || undefined
    });
    // 同步本地快照，顶部显示名立即更新
    await userStore.loadUserInfo();
    message("资料已保存", { type: "success" });
  } catch (error) {
    message((error as Error)?.message || "保存失败", { type: "error" });
  } finally {
    saving.value = false;
  }
}

async function submitPassword() {
  if (!passwordForm.currentPassword || !passwordForm.newPassword) {
    message("请填写当前密码与新密码", { type: "warning" });
    return;
  }
  if (passwordForm.newPassword !== passwordForm.confirmPassword) {
    message("两次输入的新密码不一致", { type: "warning" });
    return;
  }
  changing.value = true;
  try {
    await changePassword({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword
    });
    passwordForm.currentPassword = "";
    passwordForm.newPassword = "";
    passwordForm.confirmPassword = "";
    await userStore.loadUserInfo();
    await load();
    message("密码已修改", { type: "success" });
  } catch (error) {
    message((error as Error)?.message || "修改密码失败", { type: "error" });
  } finally {
    changing.value = false;
  }
}

onMounted(load);
</script>

<template>
  <div v-loading="loading" class="profile-page">
    <el-alert
      v-if="forceMode || profile?.mustChangePassword"
      type="warning"
      show-icon
      :closable="false"
      title="请先修改密码"
      description="当前密码由管理员重置或已超过有效期，修改后才能继续使用系统。"
      class="mb-4"
    />

    <el-row :gutter="16">
      <el-col :xs="24" :lg="10">
        <el-card shadow="never">
          <template #header>基本资料</template>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="用户名">
              {{ profile?.username || "—" }}
            </el-descriptions-item>
            <el-descriptions-item label="角色">
              {{ profile?.roleCodes?.join("、") || "—" }}
            </el-descriptions-item>
            <el-descriptions-item label="最近登录">
              {{ formatTime(profile?.lastLoginAt) }}
            </el-descriptions-item>
            <el-descriptions-item label="密码修改时间">
              {{ formatTime(profile?.passwordUpdatedAt) }}
            </el-descriptions-item>
          </el-descriptions>
          <el-form :model="infoForm" label-width="90px" class="mt-4">
            <el-form-item label="显示名">
              <el-input v-model="infoForm.displayName" maxlength="64" />
            </el-form-item>
            <el-form-item label="联系电话">
              <el-input v-model="infoForm.phone" maxlength="32" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveInfo">
                保存资料
              </el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="14">
        <el-card shadow="never">
          <template #header>修改密码</template>
          <el-form :model="passwordForm" label-width="110px">
            <el-form-item label="当前密码">
              <el-input
                v-model="passwordForm.currentPassword"
                type="password"
                show-password
                autocomplete="current-password"
              />
            </el-form-item>
            <el-form-item label="新密码">
              <el-input
                v-model="passwordForm.newPassword"
                type="password"
                show-password
                autocomplete="new-password"
              />
            </el-form-item>
            <el-form-item label="确认新密码">
              <el-input
                v-model="passwordForm.confirmPassword"
                type="password"
                show-password
                autocomplete="new-password"
              />
            </el-form-item>
            <el-form-item>
              <el-button
                type="primary"
                :loading="changing"
                @click="submitPassword"
              >
                修改密码
              </el-button>
            </el-form-item>
            <el-text type="info" size="small">
              密码至少 8 位，需包含大小写字母与数字；不能与最近 5
              次使用过的密码相同。
            </el-text>
          </el-form>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.profile-page {
  padding: 16px;
}

.mb-4 {
  margin-bottom: 16px;
}

.mt-4 {
  margin-top: 16px;
}
</style>
