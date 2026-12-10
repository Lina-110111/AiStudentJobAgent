<script setup lang="ts">
import { useRouter } from 'vue-router'
import { ElResult } from 'element-plus'

import AppButton from '@/components/common/AppButton.vue'

const router = useRouter()
</script>

<template>
  <el-result
    icon="warning"
    title="无权访问"
    sub-title="当前账号没有访问该页面所需的权限。"
  >
    <template #extra>
      <AppButton type="primary" @click="router.replace('/')">
        返回首页
      </AppButton>
    </template>
  </el-result>
</template>
