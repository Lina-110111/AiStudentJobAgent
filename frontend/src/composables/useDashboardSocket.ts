import { ref } from 'vue'

import { behaviorApi } from '@/api/behavior'
import type { RealtimeSnapshot } from '@/types/behavior'

export type DashboardSocketStatus =
  | 'IDLE'
  | 'CONNECTING'
  | 'OPEN'
  | 'RECONNECTING'
  | 'CLOSED'

interface DashboardEnvelope {
  type?: string
  pushedAt?: string
  data?: RealtimeSnapshot
  clientTimestamp?: number
}

/**
 * 实时大屏 WebSocket 客户端。
 * 复用通知模块的 /ws/notifications 端点与短期票据，只处理
 * type=DASHBOARD_SNAPSHOT 的消息；其余消息（通知/PONG 等）安全忽略。
 *
 * 可靠性：15s 心跳 + 10s PONG 超时主动重连、指数退避、
 * 页面重新可见时立即重连；组件卸载必须 disconnect。
 */
export function useDashboardSocket(
  onSnapshot: (snapshot: RealtimeSnapshot, pushedAt?: string) => void
) {
  const status = ref<DashboardSocketStatus>('IDLE')
  const reconnectCount = ref(0)
  const lastMessageAt = ref<number>(0)
  const lastError = ref('')

  let socket: WebSocket | null = null
  let reconnectTimer: number | undefined
  let heartbeatTimer: number | undefined
  let pongTimer: number | undefined
  let reconnectAttempt = 0
  let manuallyClosed = true
  let generation = 0

  function clearTimers() {
    window.clearInterval(heartbeatTimer)
    window.clearTimeout(pongTimer)
    window.clearTimeout(reconnectTimer)
    heartbeatTimer = undefined
    pongTimer = undefined
    reconnectTimer = undefined
  }

  function sendPing() {
    if (socket?.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify({ type: 'PING', clientTimestamp: Date.now() }))
    }
  }

  function scheduleReconnect() {
    if (manuallyClosed || reconnectTimer !== undefined) {
      return
    }
    status.value = 'RECONNECTING'
    const delay = Math.min(1000 * 2 ** reconnectAttempt, 15000)
    reconnectAttempt += 1
    reconnectCount.value += 1
    reconnectTimer = window.setTimeout(() => {
      reconnectTimer = undefined
      void connect()
    }, delay)
  }

  function handleMessage(raw: string) {
    let message: DashboardEnvelope
    try {
      message = JSON.parse(raw) as DashboardEnvelope
    } catch {
      return
    }
    lastMessageAt.value = Date.now()

    if (message.type === 'PONG') {
      window.clearTimeout(pongTimer)
      reconnectAttempt = 0
      return
    }
    if (message.type === 'DASHBOARD_SNAPSHOT' && message.data) {
      onSnapshot(message.data, message.pushedAt)
    }
  }

  async function connect() {
    if (socket && [WebSocket.OPEN, WebSocket.CONNECTING].includes(socket.readyState)) {
      return
    }
    manuallyClosed = false
    const currentGeneration = ++generation
    status.value = reconnectAttempt > 0 ? 'RECONNECTING' : 'CONNECTING'
    lastError.value = ''

    try {
      const ticket = await behaviorApi.dashboardWsTicket()
      if (manuallyClosed || currentGeneration !== generation) {
        return
      }
      const protocol = window.location.protocol === 'https:' ? 'wss' : 'ws'
      const base = `${protocol}://${window.location.host}`
      const url = `${base}${ticket.path}?ticket=${encodeURIComponent(ticket.ticket)}`

      const ws = new WebSocket(url)
      socket = ws
      const current = () => socket === ws && currentGeneration === generation

      ws.onopen = () => {
        if (!current()) {
          ws.close()
          return
        }
        status.value = 'OPEN'
        reconnectAttempt = 0
        sendPing()
        heartbeatTimer = window.setInterval(sendPing, 15000)
        pongTimer = window.setTimeout(() => {
          if (current()) {
            ws.close()
          }
        }, 10000)
      }

      ws.onmessage = (event) => {
        if (current()) {
          handleMessage(String(event.data))
        }
      }

      ws.onerror = () => {
        if (current()) {
          lastError.value = 'WebSocket 连接异常'
        }
      }

      ws.onclose = () => {
        if (!current()) {
          return
        }
        socket = null
        window.clearInterval(heartbeatTimer)
        window.clearTimeout(pongTimer)
        if (!manuallyClosed) {
          scheduleReconnect()
        } else {
          status.value = 'CLOSED'
        }
      }
    } catch (error) {
      if (currentGeneration !== generation || manuallyClosed) {
        return
      }
      lastError.value = error instanceof Error ? error.message : '票据获取失败'
      scheduleReconnect()
    }
  }

  function disconnect() {
    manuallyClosed = true
    generation += 1
    clearTimers()
    socket?.close()
    socket = null
    status.value = 'CLOSED'
  }

  function onVisible() {
    if (!document.hidden && !manuallyClosed && status.value !== 'OPEN') {
      window.clearTimeout(reconnectTimer)
      reconnectTimer = undefined
      void connect()
    }
  }

  document.addEventListener('visibilitychange', onVisible)

  function destroy() {
    document.removeEventListener('visibilitychange', onVisible)
    disconnect()
  }

  return {
    status,
    reconnectCount,
    lastMessageAt,
    lastError,
    connect,
    disconnect,
    destroy
  }
}
