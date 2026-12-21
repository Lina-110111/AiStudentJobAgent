import type { RouteRecordRaw } from 'vue-router'

/**
 * 操作日志路由（成员2：文件安全与日志）。
 * 只新增本模块页面，挂在 AppLayout 的 children 下，不改动其他模块路由。
 *
 * 两个入口共用同一个页面组件，差别只在可见范围：
 *  - /admin/operation-logs  全量视图，只给院系管理员、辅导员（page.system.operation-log）；
 *  - /my/operation-logs     仅本人视图，给企业 HR、学生（page.my.operation-log）。
 * 数据范围最终由后端按角色强制收敛，前端 meta.selfOnly 只决定界面怎么展示。
 */
export const auditRoutes: RouteRecordRaw[] = [
  {
    path: 'admin/operation-logs',
    name: 'operation-log',
    component: () => import('@/views/system/OperationLogView.vue'),
    meta: { title: '操作日志', permission: 'page.system.operation-log' }
  },
  {
    path: 'my/operation-logs',
    name: 'my-operation-log',
    component: () => import('@/views/system/OperationLogView.vue'),
    meta: {
      title: '我的操作记录',
      permission: 'page.my.operation-log',
      selfOnly: true
    }
  },
  {
    // 安全日志：权限 page.auth.log（23 号脚本里只授给院系管理员），
    // 数据复用登录日志与操作日志，不新增表；页面只读。
    path: 'admin/auth-logs',
    name: 'security-log',
    component: () => import('@/views/system/SecurityLogView.vue'),
    meta: { title: '安全日志', permission: 'page.auth.log' }
  }
]
