import type { RouteRecordRaw } from 'vue-router'

/**
 * 实习管理模块路由（成员4）。
 * 挂载到 AppLayout 的 children 下，避免直接修改公共路由文件。
 */
export const internshipRoutes: RouteRecordRaw[] = [
  {
    path: 'internship/my',
    name: 'internship-my',
    component: () => import('@/views/internship/InternshipMyView.vue'),
    meta: { title: '我的实习', permission: 'page.internship.my' }
  },
  {
    path: 'internship/approval',
    name: 'internship-approval',
    component: () => import('@/views/internship/InternshipApprovalView.vue'),
    meta: { title: '实习审批', permission: 'page.internship.approval' }
  },
  {
    path: 'internship/logs',
    name: 'internship-logs',
    component: () => import('@/views/internship/InternshipLogView.vue'),
    meta: { title: '实习日志', permission: 'page.internship.log' }
  },
  {
    path: 'internship/evaluation',
    name: 'internship-evaluation',
    component: () => import('@/views/internship/InternshipEvaluationView.vue'),
    meta: { title: '三方评价', permission: 'page.internship.evaluation' }
  },
  {
    path: 'internship/:id',
    name: 'internship-detail',
    component: () => import('@/views/internship/InternshipDetailView.vue'),
    meta: { title: '实习详情', permission: 'page.internship.detail' }
  }
]
