import type { RouteRecordRaw } from 'vue-router'

/**
 * 操作日志中心路由（成员2：文件安全与日志）。
 * 只新增本模块页面，挂在 AppLayout 的 children 下，不改动其他模块路由。
 */
export const auditRoutes: RouteRecordRaw[] = [
  {
    path: 'admin/operation-logs',
    name: 'operation-log',
    component: () => import('@/views/system/OperationLogView.vue'),
    meta: { title: '操作日志', permission: 'page.system.operation-log' }
  }
]
