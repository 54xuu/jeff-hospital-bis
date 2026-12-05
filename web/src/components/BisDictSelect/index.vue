<script setup lang="ts">
import { computed } from "vue";
import { useDict } from "@/composables/useDict";

defineOptions({
  name: "BisDictSelect"
});

const props = defineProps({
  /** 字典类型编码，如 gender、dept_type */
  typeCode: { type: String, required: true },
  modelValue: { type: [String, Number], default: undefined },
  placeholder: { type: String, default: "请选择" },
  clearable: { type: Boolean, default: true },
  disabled: { type: Boolean, default: false }
});

const emit = defineEmits<{
  "update:modelValue": [value: string | undefined];
}>();

const { items, loading } = useDict(props.typeCode);
const value = computed({
  get: () => props.modelValue,
  set: next => emit("update:modelValue", next as string | undefined)
});
</script>

<template>
  <el-select
    v-model="value"
    :placeholder="placeholder"
    :clearable="clearable"
    :disabled="disabled"
    :loading="loading"
  >
    <el-option
      v-for="item in items"
      :key="item.value"
      :label="item.label"
      :value="item.value"
    />
  </el-select>
</template>
