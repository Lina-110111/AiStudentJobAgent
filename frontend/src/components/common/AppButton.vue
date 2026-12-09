<script setup lang="ts">
import type { Component } from 'vue'
import { ElButton, ElIcon } from 'element-plus'

defineOptions({ inheritAttrs: false })

withDefaults(
  defineProps<{
    type?: 'primary' | 'success' | 'warning' | 'danger' | 'info' | 'text' | 'default'
    size?: 'large' | 'default' | 'small'
    nativeType?: 'button' | 'submit' | 'reset'
    loading?: boolean
    disabled?: boolean
    block?: boolean
    plain?: boolean
    round?: boolean
    icon?: Component
  }>(),
  {
    type: 'default',
    size: 'default',
    nativeType: 'button',
    loading: false,
    disabled: false,
    block: false,
    plain: false,
    round: false,
    icon: undefined
  }
)

const emit = defineEmits<{
  click: [event: MouseEvent]
}>()
</script>

<template>
  <el-button
    v-bind="$attrs"
    :class="{ 'app-button--block': block }"
    :type="type"
    :size="size"
    :native-type="nativeType"
    :loading="loading"
    :disabled="disabled"
    :plain="plain"
    :round="round"
    @click="emit('click', $event)"
  >
    <el-icon v-if="icon" class="app-button__icon">
      <component :is="icon" />
    </el-icon>
    <slot />
  </el-button>
</template>

<style scoped>
.app-button--block {
  width: 100%;
}

.app-button__icon {
  margin-right: 6px;
}
</style>
