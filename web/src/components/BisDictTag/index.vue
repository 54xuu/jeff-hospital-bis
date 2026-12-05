<script setup lang="ts">
import { computed } from "vue";
import { useDict } from "@/composables/useDict";

defineOptions({
  name: "BisDictTag"
});

const props = defineProps({
  /** 字典类型编码 */
  typeCode: { type: String, required: true },
  /** 字典值 */
  value: { type: [String, Number], default: undefined },
  /** Element Plus 标签类型 */
  tagType: { type: String, default: "info" }
});

const { labelOf } = useDict(props.typeCode);
const text = computed(() =>
  props.value === undefined || props.value === null
    ? "—"
    : labelOf(String(props.value))
);
</script>

<template>
  <el-tag :type="tagType as any" disable-transitions>{{ text }}</el-tag>
</template>
