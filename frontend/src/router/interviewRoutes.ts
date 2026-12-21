/**
 * 【AI 面试训练模块】面试模块路由
 * 功能：声明创建、历史、答题、报告 4 个页面路由。
 * 逻辑：以模块路由数组形式挂到 AppLayout 的 children 下，避免改公共路由文件；每个路由用 meta.permission 控制访问。
 */

import type { RouteRecordRaw } from 'vue-router'

/**
 * AI 面试训练模块路由（成员5）。
 * 挂载到 AppLayout 的 children 下，避免直接修改公共路由文件。
 */
export const interviewRoutes: RouteRecordRaw[] = [
  {
    path: 'interview/create',
    name: 'interview-create',
    component: () => import('@/views/interview/InterviewCreateView.vue'),
    meta: { title: '新建面试训练', permission: 'page.interview.create' }
  },
  {
    path: 'interview/history',
    name: 'interview-history',
    component: () => import('@/views/interview/InterviewHistoryView.vue'),
    meta: { title: '面试历史记录', permission: 'page.interview.history' }
  },
  {
    path: 'interview/room/:id',
    name: 'interview-room',
    component: () => import('@/views/interview/InterviewRoomView.vue'),
    meta: { title: '面试作答', permission: 'page.interview.room' }
  },
  {
    path: 'interview/report/:id',
    name: 'interview-report',
    component: () => import('@/views/interview/InterviewReportView.vue'),
    meta: { title: '面试训练报告', permission: 'page.interview.report' }
  }
]
