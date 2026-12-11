import type { RouteRecordRaw } from 'vue-router'

/**
 * 岗位匹配与申请模块路由（成员3）。
 * 挂载到 AppLayout 的 children 下，避免直接修改公共路由文件。
 */
export const jobRoutes: RouteRecordRaw[] = [
  {
    path: 'jobs',
    name: 'job-list',
    component: () => import('@/views/job/JobListView.vue'),
    meta: { title: '岗位广场', permission: 'page.job.list' }
  },
  {
    path: 'jobs/manage',
    name: 'job-manage',
    component: () => import('@/views/job/JobManageView.vue'),
    meta: { title: '岗位管理', permission: 'page.job.management' }
  },
  {
    path: 'jobs/applications',
    name: 'job-applications',
    component: () => import('@/views/job/JobApplicationView.vue'),
    meta: { title: '岗位申请', permission: 'page.job.applications' }
  }
]
