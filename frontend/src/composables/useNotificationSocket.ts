/**
 * 【实时通信与消息队列模块】通知 WebSocket 客户端
 * 功能：全局单例的实时通知连接：维护连接状态机、心跳延迟、重连次数，并把收到的通知分发给订阅者。
 * 逻辑：先申请短期票据再建连接 → 15s 心跳、10s 收不到 PONG 判定超时 → 指数退避重连（上限 30s）→ 收到通知立即 ACK 并按 eventId 去重 → 通过 subscribe 回调交给页面刷新列表。
 */

import { reactive, readonly } from 'vue'

import { notificationApi } from '@/api/notification'
import type {
  NotificationItem,
  NotificationSocketMessage,
  NotificationSocketState
} from '@/types/notification'

const state = reactive<NotificationSocketState>({
  status: 'IDLE',
  latencyMs: null,
  reconnectCount: 0,
  retryDelayMs: 0,
  lastConnectedAt: null,
  lastMessageAt: null,
  lastError: ''
})

type NotificationListener = (notification: NotificationItem) => void
const listeners = new Set<NotificationListener>()
const receivedEventIds = new Set<string>()
let socket: WebSocket | null = null
let reconnectTimer: number | undefined
let heartbeatTimer: number | undefined
let pongTimeout: number | undefined
let reconnectAttempt = 0
let manuallyClosed = true
let generation = 0

function clearHeartbeat() {
  window.clearInterval(heartbeatTimer)
  window.clearTimeout(pongTimeout)
  heartbeatTimer = undefined
  pongTimeout = undefined
}

function clearReconnect() {
  window.clearTimeout(reconnectTimer)
  reconnectTimer = undefined
}

function send(payload: object) {
  if (socket?.readyState === WebSocket.OPEN) {
    socket.send(JSON.stringify(payload))
  }
}

/** 指数退避重连：1s、2s、4s… 上限 30s；用户主动断开时不重连。 */

function scheduleReconnect() {
  if (manuallyClosed || reconnectTimer !== undefined) return
  const delay = Math.min(1000 * 2 ** reconnectAttempt, 30000)
  reconnectAttempt += 1
  state.status = 'RECONNECTING'
  state.retryDelayMs = delay
  state.reconnectCount += 1
  reconnectTimer = window.setTimeout(() => {
    reconnectTimer = undefined
    void connect()
  }, delay)
}

/** 心跳：每 15s 发一次 PING，10s 内收不到 PONG 就主动断开，交给重连逻辑处理。 */

function startHeartbeat() {
  clearHeartbeat()
  heartbeatTimer = window.setInterval(() => {
    if (socket?.readyState !== WebSocket.OPEN) return
    send({ type: 'PING', clientTimestamp: Date.now() })
    pongTimeout = window.setTimeout(() => {
      state.lastError = '心跳超时，连接已关闭并准备重连'
      socket?.close()
    }, 10000)
  }, 15000)
}

/** 前端去重：同一 eventId 只处理一次；集合超过 500 条时淘汰最早的一条，避免无限增长。 */

function rememberEvent(eventId: string): boolean {
  if (receivedEventIds.has(eventId)) return false
  receivedEventIds.add(eventId)
  if (receivedEventIds.size > 500) {
    const oldest = receivedEventIds.values().next().value
    if (oldest) receivedEventIds.delete(oldest)
  }
  return true
}

function handleMessage(message: NotificationSocketMessage) {
  state.lastMessageAt = new Date().toISOString()
  if (message.type === 'PONG') {
    window.clearTimeout(pongTimeout)
    reconnectAttempt = 0
    state.retryDelayMs = 0
    if (message.clientTimestamp) {
      state.latencyMs = Math.max(0, Date.now() - message.clientTimestamp)
    }
    return
  }
  if (message.type === 'ERROR') {
    state.lastError = message.message || '服务端返回消息错误'
    return
  }
  if (message.type !== 'NOTIFICATION' || !message.data) return

  // 无论是否为本连接重复事件，都再次 ACK，确保服务端能够清理待补发状态。
  send({ type: 'ACK', eventId: message.data.eventId })
  if (!rememberEvent(message.data.eventId)) return
  const notification: NotificationItem = {
    ...message.data,
    id: 0,
    deliveredAt: null,
    readAt: null
  }
  listeners.forEach((listener) => listener(notification))
}

/** 建立连接：先取短期票据再拼 ws/wss 地址；generation 用于让旧连接的回调失效，避免重复重连。 */

async function connect() {
  if (socket && [WebSocket.OPEN, WebSocket.CONNECTING].includes(socket.readyState)) return
  manuallyClosed = false
  clearReconnect()
  clearHeartbeat()
  state.status = reconnectAttempt > 0 ? 'RECONNECTING' : 'CONNECTING'
  state.lastError = ''
  const currentGeneration = ++generation

  try {
    const ticket = await notificationApi.wsTicket()
    if (manuallyClosed || currentGeneration !== generation) return
    const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
    const configuredBase = import.meta.env.VITE_WS_BASE_URL as string | undefined
    const base = configuredBase || `${protocol}://${window.location.host}`
    const url = `${base}${ticket.path}?ticket=${encodeURIComponent(ticket.ticket)}`
    const currentSocket = new WebSocket(url)
    socket = currentSocket
    const isCurrent = () => socket === currentSocket && currentGeneration === generation

    currentSocket.onopen = () => {
      if (!isCurrent()) {
        currentSocket.close()
        return
      }
      state.status = 'OPEN'
      state.retryDelayMs = 0
      state.lastConnectedAt = new Date().toISOString()
      startHeartbeat()
      send({ type: 'PING', clientTimestamp: Date.now() })
      pongTimeout = window.setTimeout(() => {
        if (isCurrent()) currentSocket.close()
      }, 10000)
    }
    currentSocket.onmessage = (event) => {
      if (!isCurrent()) return
      try {
        handleMessage(JSON.parse(String(event.data)) as NotificationSocketMessage)
      } catch {
        state.lastError = '收到无法解析的服务端消息'
      }
    }
    currentSocket.onerror = () => {
      if (isCurrent()) state.lastError = 'WebSocket 连接异常'
    }
    currentSocket.onclose = () => {
      if (!isCurrent()) return
      socket = null
      clearHeartbeat()
      if (!manuallyClosed) scheduleReconnect()
      else state.status = 'CLOSED'
    }
  } catch {
    if (currentGeneration !== generation || manuallyClosed) return
    state.lastError = '握手票据获取失败'
    scheduleReconnect()
  }
}

/** 主动断开：标记手动关闭并让当前 generation 失效，阻止自动重连。 */

function disconnect() {
  manuallyClosed = true
  generation += 1
  clearReconnect()
  clearHeartbeat()
  socket?.close()
  socket = null
  state.status = 'CLOSED'
  state.retryDelayMs = 0
}

function reconnect() {
  disconnect()
  reconnectAttempt = 0
  manuallyClosed = false
  void connect()
}

function subscribe(listener: NotificationListener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function useNotificationSocket() {
  return {
    state: readonly(state),
    connect,
    disconnect,
    reconnect,
    subscribe
  }
}
