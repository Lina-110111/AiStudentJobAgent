<script setup lang="ts">
import { ElForm, ElFormItem } from 'element-plus'

import AppButton from './AppButton.vue'

withDefaults(
  defineProps<{
    loading?: boolean
    labelWidth?: string | number
  }>(),
  {
    loading: false,
    labelWidth: '90px'
  }
)

const emit = defineEmits<{
  search: []
  reset: []
}>()
</script>

<template>
  <el-form class="app-search" inline :label-width="labelWidth" @submit.prevent="emit('search')">
    <slot />
    <el-form-item>
      <AppButton type="primary" native-type="submit" :loading="loading">查询</AppButton>
      <AppButton @click="emit('reset')">重置</AppButton>
    </el-form-item>
  </el-form>
</template>

<style scoped>
.app-search {
  padding: 16px 18px 0;
  margin-bottom: 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}
</style>
