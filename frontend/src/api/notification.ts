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
