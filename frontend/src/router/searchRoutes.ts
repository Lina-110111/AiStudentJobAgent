import type { RouteRecordRaw } from 'vue-router'

/**
 * 全文检索模块路由（成员3）。
 * 挂载到 AppLayout 的 children 下，避免直接修改公共路由文件。
 */
export const searchRoutes: RouteRecordRaw[] = [
  {
    path: 'search',
    name: 'search',
    component: () => import('@/views/search/SearchView.vue'),
    meta: { title: '全文检索', permission: 'page.search' }
  }
]
