/**
 * 【实时通信与消息队列模块】通知模块路由
 * 功能：声明消息通知中心页面路由。
 * 逻辑：挂载到 AppLayout 子路由，访问受 page.notification.center 权限控制。
 */

import type { RouteRecordRaw } from 'vue-router'

export const notificationRoutes: RouteRecordRaw[] = [
  {
    path: 'notifications',
    name: 'notification-center',
    component: () => import('@/views/notification/NotificationCenterView.vue'),
    meta: { title: '消息通知', permission: 'page.notification.center' }
  }
]
