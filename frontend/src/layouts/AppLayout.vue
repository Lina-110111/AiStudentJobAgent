<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Bell,
  ChatDotRound,
  DataLine,
  Document,
  HomeFilled,
  Lock,
  Memo,
  Notebook,
  Search,
  Setting,
  Star,
  Suitcase,
  Tickets,
  UserFilled
} from '@element-plus/icons-vue'
import { ElContainer, ElMain } from 'element-plus'

import AppHeader from '@/components/layout/AppHeader.vue'
import AppSidebar, { type AppMenuItem } from '@/components/layout/AppSidebar.vue'
import { useNotificationSocket } from '@/composables/useNotificationSocket'
import { useAuthStore } from '@/stores/auth'
import type { MenuNode } from '@/types/auth'

const router = useRouter()
const authStore = useAuthStore()
const notificationSocket = useNotificationSocket()
const collapsed = ref(false)

onMounted(() => void notificationSocket.connect())
onBeforeUnmount(() => notificationSocket.disconnect())

const menuIcons: Record<string, typeof HomeFilled> = {
  'menu.home': HomeFilled,
  'menu.job': Document,
  'menu.resume': Memo,
  'menu.internship': Suitcase,
  'menu.interview': ChatDotRound,
  'menu.policy': Document,
  'menu.dashboard': DataLine,
  'menu.search': Search,
  'menu.notification': Bell,
  'menu.auth': Lock,
  'menu.system': Setting
}

const pageIcons: Record<string, typeof HomeFilled> = {
  'page.home': HomeFilled,
  'page.job.list': Document,
  'page.job.management': Setting,
  'page.job.applications': UserFilled,
  'page.resume.list': Memo,
  'page.internship.my': Suitcase,
  'page.internship.approval': Tickets,
  'page.internship.evaluation': Star,
  'page.interview.create': ChatDotRound,
  'page.interview.history': Notebook,
  'page.user.management': UserFilled,
  'page.user.profile': UserFilled,
  'page.role.management': Lock,
  'page.system.dictionary': Setting,
  'page.policy.list': Document,
  'page.policy.qa': ChatDotRound,
  'page.policy.management': Setting,
  'page.search': Search,
  'page.notification.center': Bell,
  'page.dashboard.employment': DataLine,
  'page.dashboard.personal': UserFilled,
  'page.dashboard.screen': DataLine,
  'page.job.recommend': Star
}

const userRoleLabel = computed(() => {
  const labels: Record<string, string> = {
    STUDENT: '学生',
    COUNSELOR: '辅导员',
    HR: '企业 HR',
    COLLEGE_ADMIN: '院系管理员'
  }
  return authStore.roles.map((role) => labels[role] ?? role).join(' / ') || '未登录'
})

function toMenuItem(node: MenuNode): AppMenuItem | null {
  // 详情类页面路径含参数占位符（如 /internship/:id），不能作为可直接点击的菜单入口，
  // 只能从列表页进入，否则会把 ":id" 当成真实参数传给后端。
  const isNavigable = (path?: string | null) =>
    Boolean(path) && !path!.includes(':')
  const icon = pageIcons[node.code] ?? menuIcons[node.code]
  const children = node.children
    .filter((child) => isNavigable(child.path))
    .map((child) => ({
      index: child.path ?? '',
      label: child.label,
      icon: pageIcons[child.code]
    }))
  if (node.permissionType === 'MENU' && children.length === 0) {
    return null
  }
  if (node.permissionType === 'MENU' && children.length === 1
      && (!node.path || children[0].index === node.path)) {
    return children[0]
  }
  if (node.permissionType !== 'MENU' && !isNavigable(node.path)) {
    return null
  }
  return {
    index: children.length > 1 ? `group:${node.code}` : node.path || node.code,
    label: node.label,
    icon,
    children
  }
}

const menus = computed<AppMenuItem[]>(() =>
  authStore.menus
    .map(toMenuItem)
    .filter((item): item is AppMenuItem => item !== null)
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
  notificationSocket.disconnect()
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
        :user-name="authStore.user?.realName || authStore.user?.username || '用户'"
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
  flex-direction: column;
}

.app-layout__main {
  padding: 24px;
  background: #f5f8fc;
}
</style>
