<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { HomeFilled, Lock, UserFilled } from '@element-plus/icons-vue'
import { ElContainer, ElMain } from 'element-plus'

import AppHeader from '@/components/layout/AppHeader.vue'
import AppSidebar, { type AppMenuItem } from '@/components/layout/AppSidebar.vue'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()
const collapsed = ref(false)

interface PermissionMenuItem extends AppMenuItem {
  permission: string
}

const menuCandidates: PermissionMenuItem[] = [
  {
    index: '/',
    label: '项目概览',
    icon: HomeFilled,
    permission: 'page.home'
  },
  {
    index: '/admin/users',
    label: '用户管理',
    icon: UserFilled,
    permission: 'page.user.management'
  },
  {
    index: '/admin/roles',
    label: '角色与权限',
    icon: Lock,
    permission: 'page.role.management'
  }
]

const userRoleLabel = computed(() => {
  const labels: Record<string, string> = {
    STUDENT: '学生',
    COUNSELOR: '辅导员',
    HR: '企业 HR',
    COLLEGE_ADMIN: '院系管理员'
  }
  return authStore.roles.map((role) => labels[role] ?? role).join(' / ') || '未登录'
})

const menus = computed<AppMenuItem[]>(() =>
  menuCandidates
    .filter((item) => authStore.hasPermission(item.permission))
    .map(({ permission: _permission, ...item }) => item)
)

function navigate(index: string) {
  if (index !== router.currentRoute.value.path) {
    void router.push(index)
  }
}

function openProfile() {
  void router.push('/profile')
}

async function handleLogout() {
  try {
    await authStore.logout()
  } finally {
    await router.replace('/login')
  }
}
</script>

<template>
  <el-container class="app-layout">
    <AppSidebar
      :menus="menus"
      :active-index="router.currentRoute.value.path"
      :current-role="authStore.primaryRole"
      :collapsed="collapsed"
      @update:collapsed="collapsed = $event"
      @navigate="navigate"
    />
    <el-container class="app-layout__body">
      <AppHeader
        :user-name="authStore.user?.realName || authStore.user?.username || '基础工程访客'"
        :role-name="userRoleLabel"
        @profile="openProfile"
        @logout="handleLogout"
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
