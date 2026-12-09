<script setup lang="ts">
import { computed } from 'vue'
import { ElTag } from 'element-plus'

export interface AppStatusOption {
  label: string
  type?: 'success' | 'info' | 'warning' | 'danger'
}

const props = withDefaults(
  defineProps<{
    status: string | number
    options?: Record<string, AppStatusOption>
    size?: 'large' | 'default' | 'small'
  }>(),
  {
    options: () => ({}),
    size: 'default'
  }
)

const current = computed<AppStatusOption>(() => {
  const key = String(props.status)
  return props.options[key] ?? { label: key || '未知', type: 'info' }
})
</script>

<template>
  <el-tag :type="current.type" :size="size" effect="light">
    {{ current.label }}
  </el-tag>
</template>
