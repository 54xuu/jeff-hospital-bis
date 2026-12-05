<script setup lang="ts">
import { ref, type PropType } from "vue";
import type { FormInstance, FormRules } from "element-plus";

const props = defineProps({
  /** 是否打开 */
  modelValue: {
    type: Boolean,
    default: false
  },
  /** 弹窗标题 */
  title: {
    type: String,
    default: ""
  },
  /** 弹窗宽度 */
  width: {
    type: String,
    default: "600px"
  },
  /** 表单 label 宽度 */
  labelWidth: {
    type: String,
    default: "90px"
  },
  /** 表单数据 */
  model: {
    type: Object as PropType<Recordable>,
    default: undefined
  },
  /** 表单校验规则 */
  rules: {
    type: Object as PropType<FormRules>,
    default: undefined
  },
  /** 保存按钮 loading */
  loading: {
    type: Boolean,
    default: false
  }
});

const emit = defineEmits<{
  (e: "update:modelValue", value: boolean): void;
  (e: "confirm"): void;
}>();

const formRef = ref<FormInstance>();

const close = () => emit("update:modelValue", false);

/** 校验表单，通过返回 `true`，否则返回 `false` 并展示字段错误 */
async function validate(): Promise<boolean> {
  if (!formRef.value) return true;
  try {
    await formRef.value.validate();
    return true;
  } catch {
    return false;
  }
}

defineExpose({ validate });
</script>

<template>
  <el-dialog
    :model-value="props.modelValue"
    :title="title"
    :width="width"
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form
      ref="formRef"
      :model="model"
      :rules="rules"
      :label-width="labelWidth"
      @submit.prevent
    >
      <slot />
    </el-form>
    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :loading="loading" @click="emit('confirm')">
        保存
      </el-button>
    </template>
  </el-dialog>
</template>
