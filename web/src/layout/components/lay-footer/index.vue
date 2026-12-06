<script setup lang="ts">
import { getConfig } from "@/config";

const TITLE = getConfig("Title");
const COPYRIGHT = getConfig("Copyright") || TITLE;
const AUTHOR = getConfig("Author") || "Jeff";
const VERSION = getConfig("Version") || "";
const YEAR = new Date().getFullYear();
</script>

<template>
  <footer
    class="layout-footer text-[rgba(0,0,0,0.6)] dark:text-[rgba(220,220,242,0.8)]"
  >
    <span>© {{ YEAR }} {{ COPYRIGHT }}</span>
    <span class="layout-footer__author">作者 {{ AUTHOR }}</span>
    <span v-if="VERSION" class="layout-footer__version">v{{ VERSION }}</span>
  </footer>
</template>

<style lang="scss" scoped>
.layout-footer {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: center;
  width: 100%;
  padding: 0 0 8px;
  font-size: 13px;

  &__version {
    color: var(--el-text-color-secondary);
  }
}
</style>
