<script setup lang="ts">
import { ref } from 'vue'
import { ElForm, ElFormItem, type FormInstance, type FormRules } from 'element-plus'

import AppButton from './AppButton.vue'

const props = withDefaults(
  defineProps<{
    model: Record<string, unknown>
    rules?: FormRules
    labelWidth?: string | number
    labelPosition?: 'left' | 'right' | 'top'
    inline?: boolean
    showActions?: boolean
    submitText?: string
  }>(),
  {
    rules: undefined,
    labelWidth: '100px',
    labelPosition: 'right',
    inline: false,
    showActions: false,
    submitText: '提交'
  }
)

const emit = defineEmits<{
  submit: []
  reset: []
}>()

const formRef = ref<FormInstance>()

async function validate() {
  return formRef.value?.validate()
}

function resetFields() {
  formRef.value?.resetFields()
}

function handleReset() {
  resetFields()
  emit('reset')
}

function handleSubmit() {
  emit('submit')
}

defineExpose({
  validate,
  resetFields,
  clearValidate: () => formRef.value?.clearValidate()
})
</script>

<template>
  <el-form
    ref="formRef"
    :model="props.model"
    :rules="props.rules"
    :label-width="props.labelWidth"
    :label-position="props.labelPosition"
    :inline="props.inline"
    @submit.prevent="handleSubmit"
  >
    <slot />
    <el-form-item v-if="props.showActions">
      <AppButton type="primary" native-type="submit">{{ props.submitText }}</AppButton>
      <AppButton @click="handleReset">重置</AppButton>
    </el-form-item>
  </el-form>
</template>
