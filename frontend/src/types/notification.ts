/**
 * 【实时通信与消息队列模块】通知前端类型定义
 * 功能：定义通知条目、WebSocket 消息体、连接状态与运维统计结构。
 * 逻辑：连接状态 IDLE/CONNECTING/OPEN/RECONNECTING/CLOSED 与 useNotificationSocket 的状态机一一对应。
 */

export interface NotificationItem {
  id: number
  eventId: string
  notificationType: string
  title: string
  content: string
  bizType?: string | null
  bizId?: string | null
  deliveredAt?: string | null
  readAt?: string | null
  createdAt: string
}

export interface WebSocketTicket {
  ticket: string
  expiresIn: number
  path: string
}

export interface NotificationOpsStatus {
  pendingCount: number
  sendingCount: number
  failedCount: number
  oldestPendingAt?: string | null
}

export type NotificationConnectionStatus =
  | 'IDLE'
  | 'CONNECTING'
  | 'OPEN'
  | 'RECONNECTING'
  | 'CLOSED'

export interface NotificationSocketState {
  status: NotificationConnectionStatus
  latencyMs: number | null
  reconnectCount: number
  retryDelayMs: number
  lastConnectedAt: string | null
  lastMessageAt: string | null
  lastError: string
}

export interface NotificationSocketMessage {
  type: 'CONNECTED' | 'PONG' | 'NOTIFICATION' | 'ACK_OK' | 'ERROR'
  data?: Omit<NotificationItem, 'id' | 'deliveredAt' | 'readAt'>
  clientTimestamp?: number
  serverTime?: string
  eventId?: string
  message?: string
}
