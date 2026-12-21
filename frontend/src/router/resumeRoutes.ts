import type { RouteRecordRaw } from 'vue-router'

/**
 * 智能简历模块路由（成员2）。
 * 挂载到 AppLayout 的 children 下，只新增本模块页面，不改动其他模块路由。
 */
export const resumeRoutes: RouteRecordRaw[] = [
  {
    path: 'resumes',
    name: 'resume-list',
    component: () => import('@/views/resume/ResumeListView.vue'),
    meta: { title: '智能简历', permission: 'page.resume.list' }
  },
  {
    path: 'resumes/:id',
    name: 'resume-detail',
    component: () => import('@/views/resume/ResumeDetailView.vue'),
    meta: { title: '简历详情与诊断', permission: 'page.resume.detail' }
  },
  {
    path: 'resumes/:id/edit',
    name: 'resume-edit',
    component: () => import('@/views/resume/ResumeEditView.vue'),
    meta: { title: '简历在线编辑', permission: 'page.resume.edit' }
  }
]