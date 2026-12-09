<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HomeFilled } from '@element-plus/icons-vue'
import { ElContainer, ElMain } from 'element-plus'

import AppHeader from '@/components/layout/AppHeader.vue'
import AppSidebar, { type AppMenuItem } from '@/components/layout/AppSidebar.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const collapsed = ref(false)

const menus: AppMenuItem[] = [
  { index: '/', label: '项目概览', icon: HomeFilled, roles: [] }
]

const userRoleLabel = computed(() => {
  const labels: Record<string, string> = {
    STUDENT: '学生',
    COUNSELOR: '辅导员',
    HR: '企业 HR',
    COLLEGE_ADMIN: '院系管理员'
  }
  return labels[authStore.roleCode] ?? '未登录'
})

function navigate(index: string) {
  if (index !== router.currentRoute.value.path) {
    void router.push(index)
  }
}
</script>

<template>
  <el-container class="app-layout">
    <AppSidebar
      :menus="menus"
      :active-index="router.currentRoute.value.path"
      :current-role="authStore.roleCode"
      :collapsed="collapsed"
      @update:collapsed="collapsed = $event"
      @navigate="navigate"
    />
    <el-container class="app-layout__body">
      <AppHeader
        :user-name="authStore.user?.realName || authStore.user?.username || '基础工程访客'"
        :role-name="userRoleLabel"
        @logout="authStore.logout"
      />
      <el-main class="app-layout__main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.app-layout {
  min-height: 100vh;
}

.app-layout__body {
  min-width: 0;
}

.app-layout__main {
  padding: 24px;
  background: #f5f8fc;
}
</style>
