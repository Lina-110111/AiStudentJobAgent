<script setup lang="ts">
import { computed } from 'vue'
import { ElDialog } from 'element-plus'

import AppButton from './AppButton.vue'

const props = withDefaults(
  defineProps<{
    modelValue: boolean
    title: string
    width?: string | number
    confirmText?: string
    cancelText?: string
    confirmLoading?: boolean
    showFooter?: boolean
    destroyOnClose?: boolean
  }>(),
  {
    width: '560px',
    confirmText: '确定',
    cancelText: '取消',
    confirmLoading: false,
    showFooter: true,
    destroyOnClose: true
  }
)

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  confirm: []
  cancel: []
  closed: []
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

function handleCancel() {
  emit('cancel')
  visible.value = false
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="title"
    :width="width"
    :destroy-on-close="destroyOnClose"
    append-to-body
    @closed="emit('closed')"
  >
    <slot />
    <template v-if="showFooter" #footer>
      <slot name="footer" :cancel="handleCancel" :confirm="() => emit('confirm')">
        <AppButton @click="handleCancel">{{ cancelText }}</AppButton>
        <AppButton type="primary" :loading="confirmLoading" @click="emit('confirm')">
          {{ confirmText }}
        </AppButton>
      </slot>
    </template>
  </el-dialog>
</template>
