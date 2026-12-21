/**
 * 【实时通信与消息队列模块】通知中心接口封装
 * 功能：封装通知分页、未读数、WebSocket 票据、ACK、已读以及运维查询与失败重投接口。
 * 逻辑：wsTicket 用于换取 60 秒短期票据再建立 WebSocket；运维接口仅对拥有 api.notification.ops 的管理员开放。
 */

import { http } from './http'

import type { PageResult } from '@/types/api'
import type {
  NotificationItem,
  NotificationOpsStatus,
  WebSocketTicket
} from '@/types/notification'

export const notificationApi = {
  page(params: { page: number; size: number; onlyUnread: boolean }) {
    return http.get<PageResult<NotificationItem>>('/notifications/page', { params })
  },
  unreadCount() {
    return http.get<{ count: number }>('/notifications/unread-count')
  },
  wsTicket() {
    return http.post<WebSocketTicket>('/notifications/ws-ticket')
  },
  acknowledge(eventId: string) {
    return http.post<void>(`/notifications/${encodeURIComponent(eventId)}/ack`)
  },
  markRead(eventId: string) {
    return http.post<void>(`/notifications/${encodeURIComponent(eventId)}/read`)
  },
  markAllRead() {
    return http.post<{ count: number }>('/notifications/read-all')
  },
  opsStatus() {
    return http.get<NotificationOpsStatus>('/notifications/ops/status')
  },
  retryFailed(limit = 50) {
    return http.post<{ count: number }>('/notifications/ops/retry-failed', undefined, {
      params: { limit }
    })
  }
}
