import type { Router } from 'vue-router'

import { getToken } from '@/utils/token'
import type { BehaviorEventItem } from '@/types/behavior'

/**
 * 轻量行为采集 SDK（成员6）。
 * - 批量队列 + 定时/页面隐藏时上报；
 * - 每条事件带前端 eventId，服务端 (user_id, event_id) 唯一键幂等去重；
 * - 使用原生 fetch 静默上报，失败不弹全局错误提示，不影响正常业务；
 * - userId 不由前端提供，身份完全由后端 JWT 解析。
 */

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1'
const FLUSH_INTERVAL_MS = 6000
const FLUSH_THRESHOLD = 10
const MAX_QUEUE = 100
const SESSION_KEY = 'job-agent-session-id'

const queue: BehaviorEventItem[] = []
let flushing = false
let timer: number | undefined
let routerBound = false

function getSessionId(): string {
  try {
    let id = sessionStorage.getItem(SESSION_KEY)
    if (!id) {
      id = generateId()
      sessionStorage.setItem(SESSION_KEY, id)
    }
    return id
  } catch {
    return generateId()
  }
}

function generateId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID().replace(/-/g, '')
  }
  return `${Date.now().toString(36)}${Math.random().toString(36).slice(2, 12)}`
}

export function trackBehavior(event: Omit<BehaviorEventItem, 'eventId' | 'sessionId'>) {
  // 未登录（登录/注册页）不采集，避免产生无主事件。
  if (!getToken()) {
    return
  }
  if (queue.length >= MAX_QUEUE) {
    queue.shift()
  }
  queue.push({
    eventId: generateId(),
    sessionId: getSessionId(),
    ...event
  })
  if (queue.length >= FLUSH_THRESHOLD) {
    void flush()
  }
}

async function flush(useKeepalive = false) {
  if (flushing || queue.length === 0 || !getToken()) {
    return
  }
  flushing = true
  const events = queue.splice(0, Math.min(queue.length, 50))
  try {
    const response = await fetch(`${BASE_URL}/behavior/events`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${getToken()}`
      },
      body: JSON.stringify({ events }),
      keepalive: useKeepalive
    })
    // 服务端暂时不可用或触发限流时保留批次，等待下一次上报。
    // 401/403 等权限问题不重试，避免失效登录态持续堆积队列。
    if (!response.ok && (response.status >= 500 || response.status === 408 || response.status === 429)) {
      if (queue.length < MAX_QUEUE) {
        queue.unshift(...events)
      }
    }
  } catch {
    // 网络失败时放回队列等待下次重试；eventId 幂等保证不会重复计数。
    if (queue.length < MAX_QUEUE) {
      queue.unshift(...events)
    }
  } finally {
    flushing = false
  }
}

function ensureTimer() {
  if (timer !== undefined || typeof window === 'undefined') {
    return
  }
  timer = window.setInterval(() => void flush(), FLUSH_INTERVAL_MS)

  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'hidden') {
      void flush(true)
    }
  })
  window.addEventListener('pagehide', () => void flush(true))
}

/**
 * 绑定路由 PV 采集。在路由创建后调用一次，重复调用安全。
 */
export function setupBehaviorTracker(router: Router) {
  if (routerBound) {
    return
  }
  routerBound = true
  ensureTimer()

  router.afterEach((to) => {
    if (!getToken() || to.meta.public) {
      return
    }
    trackBehavior({
      eventType: 'PAGE_VIEW',
      targetType: 'PAGE',
      targetId: to.fullPath?.slice(0, 64) || to.path,
      source: 'ROUTER'
    })
  })
}
