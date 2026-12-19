import type { RouteRecordRaw } from 'vue-router'

/**
 * 成员6 第三阶段：个人就业看板、行为推荐、实时数据大屏路由。
 * 统一挂在 AppLayout children 下；大屏页内部使用 fixed 全屏容器覆盖侧边栏。
 */
export const behaviorRoutes: RouteRecordRaw[] = [
  {
    path: 'dashboard/personal',
    name: 'personal-dashboard',
    component: () => import('@/views/dashboard/PersonalDashboardView.vue'),
    meta: { title: '我的就业数据', permission: 'page.dashboard.personal' }
  },
  {
    path: 'jobs/recommendations',
    name: 'job-recommendations',
    component: () => import('@/views/behavior/JobRecommendView.vue'),
    meta: { title: '智能岗位推荐', permission: 'page.job.recommend' }
  },
  {
    path: 'screen/employment',
    name: 'realtime-screen',
    component: () => import('@/views/dashboard/RealtimeScreenView.vue'),
    meta: { title: '实时数据大屏', permission: 'page.dashboard.screen' }
  }
]
