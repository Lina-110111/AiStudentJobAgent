import type { RouteRecordRaw } from 'vue-router'

export const notificationRoutes: RouteRecordRaw[] = [
  {
    path: 'notifications',
    name: 'notification-center',
    component: () => import('@/views/notification/NotificationCenterView.vue'),
    meta: { title: '消息通知', permission: 'page.notification.center' }
  }
]
