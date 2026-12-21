import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

import { useAuthStore } from '@/stores/auth'
import { setupBehaviorTracker } from '@/composables/useBehaviorTracker'
import { auditRoutes } from './auditRoutes'
import { behaviorRoutes } from './behaviorRoutes'
import { internshipRoutes } from './internshipRoutes'
import { interviewRoutes } from './interviewRoutes'
import { jobRoutes } from './jobRoutes'
import { notificationRoutes } from './notificationRoutes'
import { resumeRoutes } from './resumeRoutes'
import { searchRoutes } from './searchRoutes'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    public?: boolean
    requiresAuth?: boolean
    permission?: string
    /** 仅本人数据视图（操作日志：学生 / 企业 HR 只看自己的操作记录） */
    selfOnly?: boolean
  }
}

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { title: '学生注册', public: true }
  },
  {
    path: '/accept-invitation',
    name: 'accept-invitation',
    component: () => import('@/views/auth/AcceptInvitationView.vue'),
    meta: { title: '接受账号邀请', public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/AppLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/HomeView.vue'),
        meta: { title: '项目概览', permission: 'page.home' }
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/user/ProfileView.vue'),
        meta: { title: '个人资料', permission: 'page.user.profile' }
      },
      ...jobRoutes,
      ...resumeRoutes,
      ...internshipRoutes,
      ...interviewRoutes,
      ...searchRoutes,
      ...notificationRoutes,
      ...behaviorRoutes,
      {
        path: 'admin/users',
        name: 'user-management',
        component: () => import('@/views/user/UserManagementView.vue'),
        meta: { title: '用户管理', permission: 'page.user.management' }
      },
      {
        path: 'admin/roles',
        name: 'role-management',
        component: () => import('@/views/role/RoleManagementView.vue'),
        meta: { title: '角色与权限', permission: 'page.role.management' }
      },
      {
        path: 'admin/dictionaries',
        name: 'dictionary-management',
        component: () => import('@/views/system/DictionaryManagementView.vue'),
        meta: { title: '数据字典管理', permission: 'page.system.dictionary' }
      },
      ...auditRoutes,
      {
        path: 'policies',
        name: 'policy-center',
        component: () => import('@/views/policy/PolicyCenterView.vue'),
        meta: { title: '政策中心', permission: 'page.policy.list' }
      },
      {
        path: 'policies/qa',
        name: 'policy-qa',
        component: () => import('@/views/policy/PolicyQaView.vue'),
        meta: { title: '政策智能问答', permission: 'page.policy.qa' }
      },
      {
        path: 'policies/manage',
        name: 'policy-management',
        component: () => import('@/views/policy/PolicyManagementView.vue'),
        meta: { title: '政策知识库管理', permission: 'page.policy.management' }
      },
      {
        path: 'dashboard/employment',
        name: 'employment-dashboard',
        component: () => import('@/views/dashboard/EmploymentDashboardView.vue'),
        meta: { title: '就业数据看板', permission: 'page.dashboard.employment' }
      },
      {
        path: '403',
        name: 'forbidden',
        component: () => import('@/views/error/ForbiddenView.vue'),
        meta: { title: '无权访问' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const authStore = useAuthStore()

  if (to.meta.public) {
    if (!authStore.isLoggedIn) {
      return true
    }
    const valid = await authStore.ensureUser()
    if (!valid) {
      return true
    }
    if (authStore.user?.mustChangePassword) {
      return { name: 'profile' }
    }
    return { name: 'home' }
  }

  if (!authStore.isLoggedIn) {
    return {
      name: 'login',
      query: { redirect: to.fullPath }
    }
  }

  const valid = await authStore.ensureUser()
  if (!valid) {
    return {
      name: 'login',
      query: { redirect: to.fullPath }
    }
  }

  if (authStore.user?.mustChangePassword && to.name !== 'profile') {
    return { name: 'profile' }
  }

  if (to.meta.permission && !authStore.hasPermission(to.meta.permission)) {
    return { name: 'forbidden' }
  }
  return true
})

router.afterEach((to) => {
  document.title = to.meta.title ? `${String(to.meta.title)} | AiStudentJobAgent` : 'AiStudentJobAgent'
})

setupBehaviorTracker(router)

export default router
