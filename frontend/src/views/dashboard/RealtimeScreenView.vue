<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import {
  GridComponent,
  LegendComponent,
  TooltipComponent
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsType } from 'echarts/core'

import { behaviorApi } from '@/api/behavior'
import { useDashboardSocket } from '@/composables/useDashboardSocket'
import type { DashboardSocketStatus } from '@/composables/useDashboardSocket'
import type { RealtimeSnapshot } from '@/types/behavior'

echarts.use([
  LineChart,
  BarChart,
  PieChart,
  GridComponent,
  LegendComponent,
  TooltipComponent,
  CanvasRenderer
])

const DESIGN_WIDTH = 1920
const DESIGN_HEIGHT = 1080
const FALLBACK_POLL_MS = 7000
const WS_HEALTHY_POLL_MS = 30000
const STALE_THRESHOLD_MS = 20000

const router = useRouter()

const scale = ref(1)
const nowText = ref('')
const snapshot = ref<RealtimeSnapshot | null>(null)
const lastUpdatedText = ref('--:--:--')
const lastRestSuccessAt = ref(0)
const failCount = ref(0)
const restFailed = ref(false)
const stale = ref(false)
const isFullscreen = ref(false)
const wsStatus = ref<DashboardSocketStatus>('IDLE')

const trendEl = ref<HTMLDivElement>()
const typeEl = ref<HTMLDivElement>()
const hotJobsEl = ref<HTMLDivElement>()

let trendChart: EChartsType | null = null
let typeChart: EChartsType | null = null
let hotJobsChart: EChartsType | null = null
let pollTimer: number | undefined
let watchdogTimer: number | undefined
let clockTimer: number | undefined
let inflight = false
let disposed = false

const socket = useDashboardSocket((data, pushedAt) => {
  applySnapshot(data, 'websocket', pushedAt)
})
wsStatus.value = socket.status.value
const stopWsStatusWatch = watch(socket.status, (value) => {
  wsStatus.value = value
  // WS 恢复后立即拉一次 REST 快照补齐断线期间可能错过的聚合变化。
  if (value === 'OPEN' && disposed === false) {
    void fetchSnapshot()
  }
})

const status = computed<'loading' | 'live' | 'error' | 'stale'>(() => {
  if (!snapshot.value) {
    return 'loading'
  }
  if (wsStatus.value === 'OPEN') {
    return 'live'
  }
  if (restFailed.value) {
    return 'error'
  }
  if (stale.value) {
    return 'stale'
  }
  return 'live'
})

const showBanner = computed(() =>
  wsStatus.value === 'CONNECTING'
  || wsStatus.value === 'RECONNECTING'
  || status.value === 'stale'
  || status.value === 'error'
)

const statusText = computed(() => {
  switch (wsStatus.value) {
    case 'OPEN':
      return 'WebSocket 实时推送已连接 · 事件驱动'
    case 'CONNECTING':
      return 'WebSocket 连接中 · 同时使用 HTTP 快照'
    case 'RECONNECTING':
      return 'WebSocket 断线重连中 · HTTP 轮询兜底'
    case 'CLOSED':
      return 'WebSocket 未连接 · HTTP 轮询兜底'
    default:
      return '实时通道初始化中'
  }
})

const bannerText = computed(() => {
  if (wsStatus.value === 'RECONNECTING' || wsStatus.value === 'CONNECTING') {
    return `实时通道不稳定（${socket.reconnectCount.value} 次重连），已自动切换 ${FALLBACK_POLL_MS / 1000}s HTTP 轮询，恢复后切回推送。`
  }
  if (restFailed.value) {
    return `HTTP 快照连续获取失败（第 ${failCount.value} 次），正在重试；最后更新 ${lastUpdatedText.value}。`
  }
  if (status.value === 'stale') {
    return `数据流延迟：超过 ${STALE_THRESHOLD_MS / 1000} 秒未获取到新快照，正在重试；最后更新 ${lastUpdatedText.value}。`
  }
  return statusText.value
})

const TYPE_LABELS: Record<string, string> = {
  PAGE_VIEW: '页面浏览',
  VIEW_JOB: '岗位浏览',
  CLICK_JOB: '岗位点击',
  SEARCH_JOB: '岗位搜索',
  APPLY_JOB: '岗位投递',
  VIEW_POLICY: '政策浏览',
  VIEW_DASHBOARD: '看板访问'
}

const stageStyle = computed(() => ({
  width: `${DESIGN_WIDTH}px`,
  height: `${DESIGN_HEIGHT}px`,
  transform: `translate(-50%, -50%) scale(${scale.value})`
}))

const trendData = computed(() => snapshot.value?.minuteTrend ?? [])
const typeData = computed(() => snapshot.value?.eventTypeDistribution ?? [])
const hotJobs = computed(() => snapshot.value?.hotJobs ?? [])
const keywords = computed(() => snapshot.value?.hotKeywords ?? [])
const funnel = computed(() => snapshot.value?.funnel)
const recommend = computed(() => snapshot.value?.recommendation)

const maxKeyword = computed(() =>
  keywords.value.reduce((max, item) => Math.max(max, item.value), 1)
)

const funnelRows = computed(() => {
  const f = funnel.value
  if (!f) {
    return []
  }
  const rows = [
    { key: 'VIEW_JOB', label: '岗位浏览', value: f.viewJob },
    { key: 'CLICK_JOB', label: '岗位点击', value: f.clickJob },
    { key: 'SEARCH_JOB', label: '岗位搜索', value: f.searchJob },
    { key: 'APPLY_JOB', label: '岗位投递', value: f.applyJob }
  ]
  const max = rows.reduce((m, row) => Math.max(m, row.value), 1)
  return rows.map((row, index) => {
    const prev = index > 0 ? rows[index - 1].value : 0
    const rate = prev > 0 && index > 0 ? (row.value / prev) * 100 : null
    return {
      ...row,
      widthPercent: Math.max(row.value > 0 ? 8 : 2, (row.value / max) * 100),
      rate
    }
  })
})

function updateScale() {
  const widthScale = window.innerWidth / DESIGN_WIDTH
  const heightScale = window.innerHeight / DESIGN_HEIGHT
  scale.value = Math.min(widthScale, heightScale)
}

function updateClock() {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  nowText.value =
    `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ` +
    `${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
}

function initCharts() {
  if (trendEl.value) {
    trendChart = echarts.init(trendEl.value)
  }
  if (typeEl.value) {
    typeChart = echarts.init(typeEl.value)
  }
  if (hotJobsEl.value) {
    hotJobsChart = echarts.init(hotJobsEl.value)
  }
  renderCharts()
}

function renderCharts() {
  // 大屏轮询刷新：统一关闭动画并使用 merge 模式 setOption，
  // 不销毁/重建实例，避免“动画每次重播”和实例泄漏。
  trendChart?.setOption({
    animation: false,
    grid: { left: 48, right: 24, top: 36, bottom: 40 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: trendData.value.map((point) => point.time),
      axisLine: { lineStyle: { color: '#3a5a80' } },
      axisLabel: { color: '#9fb8d4', fontSize: 14 }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: 'rgba(90,130,170,0.18)' } },
      axisLabel: { color: '#9fb8d4', fontSize: 14 }
    },
    series: [
      {
        name: '事件数',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 7,
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(64,158,255,0.45)' },
            { offset: 1, color: 'rgba(64,158,255,0.02)' }
          ])
        },
        lineStyle: { color: '#49b6ff', width: 3 },
        itemStyle: { color: '#7fd4ff' },
        data: trendData.value.map((point) => point.count)
      }
    ]
  })

  typeChart?.setOption({
    animation: false,
    tooltip: { trigger: 'item' },
    legend: {
      bottom: 0,
      textStyle: { color: '#9fb8d4', fontSize: 13 },
      type: 'scroll'
    },
    series: [
      {
        name: '事件类型',
        type: 'pie',
        radius: ['42%', '66%'],
        center: ['50%', '44%'],
        label: {
          color: '#cfe2f7',
          fontSize: 13,
          formatter: '{b} {c}'
        },
        itemStyle: { borderColor: '#0b1b33', borderWidth: 2 },
        data: typeData.value.map((item) => ({
          name: TYPE_LABELS[item.name] ?? item.name,
          value: item.value
        }))
      }
    ],
    color: ['#49b6ff', '#36cfc9', '#73d13d', '#ffc53d', '#ff7a45', '#b37feb', '#597ef7']
  })

  const jobs = [...hotJobs.value].slice(0, 8).reverse()
  hotJobsChart?.setOption({
    animation: false,
    grid: { left: 8, right: 36, top: 16, bottom: 16, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      formatter(params: unknown) {
        const list = params as Array<{ dataIndex: number; value: number }>
        if (!list.length) {
          return ''
        }
        const job = jobs[list[0].dataIndex]
        return `${job?.jobName ?? ''}<br/>事件 ${job?.eventCount ?? 0} 次 · ${job?.userCount ?? 0} 人`
      }
    },
    xAxis: {
      type: 'value',
      minInterval: 1,
      splitLine: { lineStyle: { color: 'rgba(90,130,170,0.18)' } },
      axisLabel: { color: '#9fb8d4', fontSize: 13 }
    },
    yAxis: {
      type: 'category',
      data: jobs.map((job) =>
        job.jobName.length > 10 ? `${job.jobName.slice(0, 10)}…` : job.jobName
      ),
      axisLine: { lineStyle: { color: '#3a5a80' } },
      axisLabel: { color: '#cfe2f7', fontSize: 13 }
    },
    series: [
      {
        name: '行为数',
        type: 'bar',
        barMaxWidth: 18,
        itemStyle: {
          borderRadius: [0, 8, 8, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 1, 0, [
            { offset: 0, color: '#1d5fa8' },
            { offset: 1, color: '#36cfc9' }
          ])
        },
        label: { show: true, position: 'right', color: '#9fe8e4', fontSize: 13 },
        data: jobs.map((job) => job.eventCount)
      }
    ]
  })
}

function applySnapshot(data: RealtimeSnapshot, source: 'rest' | 'websocket', pushedAt?: string) {
  if (disposed) {
    return
  }
  snapshot.value = data
  if (source === 'rest') {
    lastRestSuccessAt.value = Date.now()
    restFailed.value = false
    stale.value = false
    failCount.value = 0
  }
  const date = pushedAt ? new Date(pushedAt) : new Date()
  lastUpdatedText.value = Number.isNaN(date.getTime())
    ? new Date().toLocaleTimeString('zh-CN', { hour12: false })
    : date.toLocaleTimeString('zh-CN', { hour12: false })
  renderCharts()
}

async function fetchSnapshot() {
  if (inflight || disposed || document.hidden) {
    return
  }
  inflight = true
  try {
    const data = await behaviorApi.realtimeSnapshot()
    applySnapshot(data, 'rest')
  } catch (error) {
    if (disposed) {
      return
    }
    failCount.value += 1
    restFailed.value = true
    console.warn('大屏 REST 快照获取失败', error)
  } finally {
    inflight = false
  }
}

/**
 * 自适应兜底轮询：
 * - WebSocket 正常时仅每 30s 做一次补偿校验；
 * - WS 未连接/重连时每 7s 轮询，保证大屏不冻结；
 * - 页面隐藏时暂停调度，可见时立即刷新。
 */
function schedulePoll() {
  if (pollTimer !== undefined) {
    window.clearTimeout(pollTimer)
  }
  const delay = wsStatus.value === 'OPEN' ? WS_HEALTHY_POLL_MS : FALLBACK_POLL_MS
  pollTimer = window.setTimeout(async () => {
    if (!document.hidden) {
      await fetchSnapshot()
    }
    if (!disposed) {
      schedulePoll()
    }
  }, delay)
}

function startWatchdog() {
  watchdogTimer = window.setInterval(() => {
    if (document.hidden || wsStatus.value === 'OPEN') {
      return
    }
    if (lastRestSuccessAt.value
        && Date.now() - lastRestSuccessAt.value > STALE_THRESHOLD_MS) {
      stale.value = true
    }
  }, 2000)

  document.addEventListener('visibilitychange', onVisibilityChange)
}

function onVisibilityChange() {
  if (!document.hidden) {
    void fetchSnapshot()
  }
}

async function toggleFullscreen() {
  try {
    if (!document.fullscreenElement) {
      await document.documentElement.requestFullscreen()
      isFullscreen.value = true
    } else {
      await document.exitFullscreen()
      isFullscreen.value = false
    }
  } catch {
    // 某些浏览器/内嵌环境禁止全屏，缩放适配仍然可用。
  }
}

function exitScreen() {
  void router.push('/dashboard/employment')
}

onMounted(() => {
  updateScale()
  updateClock()
  window.addEventListener('resize', updateScale)
  clockTimer = window.setInterval(updateClock, 1000)
  initCharts()
  void fetchSnapshot().then(() => schedulePoll())
  startWatchdog()
  void socket.connect()
})

onBeforeUnmount(() => {
  disposed = true
  stopWsStatusWatch()
  socket.destroy()
  window.removeEventListener('resize', updateScale)
  document.removeEventListener('visibilitychange', onVisibilityChange)
  if (pollTimer !== undefined) {
    window.clearTimeout(pollTimer)
  }
  if (watchdogTimer !== undefined) {
    window.clearInterval(watchdogTimer)
  }
  if (clockTimer !== undefined) {
    window.clearInterval(clockTimer)
  }
  // 必须显式释放 ECharts 实例，防止大屏反复进出造成内存泄漏。
  trendChart?.dispose()
  typeChart?.dispose()
  hotJobsChart?.dispose()
  trendChart = null
  typeChart = null
  hotJobsChart = null
  if (document.fullscreenElement) {
    void document.exitFullscreen().catch(() => undefined)
  }
})
</script>

<template>
  <div class="screen-root">
    <div class="screen-stage" :style="stageStyle">
      <header class="screen-header">
        <div class="header-side">
          <span class="scope-tag">{{ snapshot?.scopeType ?? '—' }}</span>
          <span class="scope-desc">{{ snapshot?.scopeDescription ?? '数据范围加载中' }}</span>
        </div>
        <h1 class="header-title">学生就业行为实时分析大屏</h1>
        <div class="header-right">
          <span class="clock">{{ nowText }}</span>
          <span class="conn" :class="`conn--${status}`">
            <i class="dot" />
            {{ statusText }}
          </span>
          <button class="screen-btn" type="button" @click="toggleFullscreen">
            {{ isFullscreen ? '退出全屏' : '全屏投屏' }}
          </button>
          <button class="screen-btn screen-btn--ghost" type="button" @click="exitScreen">
            退出大屏
          </button>
        </div>
      </header>

      <div v-if="showBanner" class="stream-banner">
        {{ bannerText }}
      </div>

      <div v-if="snapshot?.notice" class="notice-bar">{{ snapshot.notice }}</div>

      <main class="screen-main">
        <section class="col col--left">
          <div class="panel">
            <h2 class="panel-title">行为类型分布（今日）</h2>
            <div ref="typeEl" class="chart chart--pie" />
          </div>
          <div class="panel panel--grow">
            <h2 class="panel-title">转化漏斗（近 24 小时）</h2>
            <div class="funnel">
              <div v-for="row in funnelRows" :key="row.key" class="funnel-row">
                <div class="funnel-label">
                  <span>{{ row.label }}</span>
                  <strong>{{ row.value }}</strong>
                </div>
                <div class="funnel-track">
                  <div class="funnel-bar" :style="{ width: `${row.widthPercent}%` }" />
                </div>
                <span v-if="row.rate !== null" class="funnel-rate">
                  上层转化 {{ row.rate.toFixed(1) }}%
                </span>
              </div>
              <p v-if="!funnelRows.length" class="empty-mini">暂无数据</p>
            </div>
          </div>
        </section>

        <section class="col col--center">
          <div class="kpi-grid">
            <div class="kpi-card">
              <p>今日行为事件</p>
              <strong>{{ snapshot?.todayEvents ?? 0 }}</strong>
              <span>次采集</span>
            </div>
            <div class="kpi-card kpi-card--cyan">
              <p>近 30 分钟事件</p>
              <strong>{{ snapshot?.eventsLast30Minutes ?? 0 }}</strong>
              <span>实时增量</span>
            </div>
            <div class="kpi-card kpi-card--green">
              <p>今日活跃用户</p>
              <strong>{{ snapshot?.activeUsersToday ?? 0 }}</strong>
              <span>人</span>
            </div>
            <div class="kpi-card kpi-card--gold">
              <p>推荐点击率</p>
              <strong>{{ recommend?.clickThroughRate ?? 0 }}%</strong>
              <span>
                {{ recommend?.clicks ?? 0 }} / {{ recommend?.impressions ?? 0 }}
              </span>
            </div>
          </div>

          <div class="panel panel--trend">
            <h2 class="panel-title">近 30 分钟行为趋势（按分钟）</h2>
            <div ref="trendEl" class="chart chart--trend" />
          </div>

          <div class="panel panel--jobs">
            <h2 class="panel-title">热门岗位行为榜（近 24 小时 TOP8）</h2>
            <div ref="hotJobsEl" class="chart chart--jobs" />
          </div>
        </section>

        <section class="col col--right">
          <div class="panel">
            <h2 class="panel-title">热搜关键词</h2>
            <div class="keywords">
              <span
                v-for="item in keywords.slice(0, 14)"
                :key="item.name"
                class="keyword"
                :style="{
                  fontSize: `${15 + (item.value / maxKeyword) * 15}px`,
                  opacity: 0.65 + (item.value / maxKeyword) * 0.35
                }"
              >
                {{ item.name }}
                <em>{{ item.value }}</em>
              </span>
              <p v-if="!keywords.length" class="empty-mini">暂无搜索词</p>
            </div>
          </div>

          <div class="panel panel--grow">
            <h2 class="panel-title">行为驱动推荐效果（近 24 小时）</h2>
            <div class="rec-grid">
              <div class="rec-item">
                <span>推荐曝光</span>
                <strong>{{ recommend?.impressions ?? 0 }}</strong>
              </div>
              <div class="rec-item">
                <span>推荐点击/浏览</span>
                <strong>{{ recommend?.clicks ?? 0 }}</strong>
              </div>
              <div class="rec-item">
                <span>推荐后投递</span>
                <strong>{{ recommend?.applies ?? 0 }}</strong>
              </div>
              <div class="rec-item rec-item--accent">
                <span>点击率</span>
                <strong>{{ recommend?.clickThroughRate ?? 0 }}%</strong>
              </div>
            </div>
            <p class="rec-tip">
              推荐位点击事件以 source=RECOMMEND 标记；曝光来自 job_recommendation 批次快照。
            </p>
          </div>

          <div class="panel">
            <h2 class="panel-title">数据时效</h2>
            <ul class="meta-list">
              <li><span>最近快照时间</span><b>{{ lastUpdatedText }}</b></li>
              <li>
                <span>近 30 分钟活跃</span>
                <b>{{ snapshot?.activeUsersLast30Minutes ?? 0 }} 人</b>
              </li>
              <li><span>数据模式</span><b>{{ snapshot?.dataMode ?? 'REAL' }}</b></li>
              <li>
                <span>演示数据</span>
                <b :class="snapshot?.demoData ? 'warn' : 'ok'">
                  {{ snapshot?.demoData ? '含 is_demo 种子' : '无' }}
                </b>
              </li>
            </ul>
          </div>
        </section>
      </main>
    </div>
  </div>
</template>

<style scoped>
.screen-root {
  position: fixed;
  inset: 0;
  z-index: 3000;
  overflow: hidden;
  background:
    radial-gradient(circle at 20% 0%, rgba(31, 95, 153, 0.35), transparent 45%),
    radial-gradient(circle at 85% 100%, rgba(20, 120, 110, 0.28), transparent 45%),
    #071426;
}

.screen-stage {
  position: absolute;
  left: 50%;
  top: 50%;
  transform-origin: center center;
  color: #d7e8fa;
  display: flex;
  flex-direction: column;
  padding: 0 28px 24px;
  box-sizing: border-box;
}

.screen-header {
  height: 84px;
  flex: 0 0 84px;
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  gap: 20px;
  border-bottom: 1px solid rgba(86, 145, 200, 0.25);
}

.header-title {
  margin: 0;
  font-size: 34px;
  letter-spacing: 4px;
  text-align: center;
  background: linear-gradient(180deg, #ffffff, #8fd3ff);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
  text-shadow: 0 4px 18px rgba(40, 140, 220, 0.25);
}

.header-side {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.scope-tag {
  align-self: flex-start;
  padding: 2px 10px;
  border: 1px solid rgba(73, 182, 255, 0.5);
  border-radius: 999px;
  color: #7fd4ff;
  font-size: 13px;
}

.scope-desc {
  color: #7f9cba;
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 12px;
  justify-content: flex-end;
}

.clock {
  color: #a9c6e4;
  font-size: 16px;
  font-variant-numeric: tabular-nums;
}

.conn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 13px;
  border: 1px solid rgba(90, 140, 190, 0.35);
  color: #9fb8d4;
  max-width: 330px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.conn .dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #8a99aa;
  flex: 0 0 8px;
}

.conn--live {
  color: #7fe0c3;
  border-color: rgba(54, 207, 201, 0.4);
}

.conn--live .dot {
  background: #36cfc9;
  box-shadow: 0 0 10px #36cfc9;
}

.conn--stale,
.conn--error {
  color: #ffc069;
  border-color: rgba(255, 197, 61, 0.45);
}

.conn--stale .dot,
.conn--error .dot {
  background: #ffc53d;
  box-shadow: 0 0 10px #ffc53d;
}

.screen-btn {
  padding: 7px 14px;
  border-radius: 8px;
  border: 1px solid rgba(73, 182, 255, 0.55);
  background: rgba(30, 110, 180, 0.25);
  color: #d7efff;
  font-size: 14px;
  cursor: pointer;
}

.screen-btn:hover {
  background: rgba(40, 140, 220, 0.4);
}

.screen-btn--ghost {
  border-color: rgba(150, 175, 200, 0.35);
  background: transparent;
  color: #9fb8d4;
}

.stream-banner {
  margin-top: 10px;
  padding: 9px 16px;
  border-radius: 8px;
  background: rgba(150, 90, 20, 0.22);
  border: 1px solid rgba(255, 180, 80, 0.45);
  color: #ffd591;
  font-size: 14px;
}

.notice-bar {
  margin-top: 10px;
  padding: 8px 16px;
  border-radius: 8px;
  background: rgba(30, 90, 140, 0.2);
  border: 1px solid rgba(90, 160, 220, 0.3);
  color: #a9d4f5;
  font-size: 13px;
}

.screen-main {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 430px 1fr 430px;
  gap: 18px;
  margin-top: 16px;
}

.col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}

.panel {
  background: linear-gradient(160deg, rgba(18, 46, 78, 0.72), rgba(10, 28, 50, 0.72));
  border: 1px solid rgba(74, 130, 180, 0.28);
  border-radius: 14px;
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  min-height: 0;
  box-shadow: inset 0 0 30px rgba(30, 90, 150, 0.08);
}

.panel--grow {
  flex: 1;
}

.panel--trend {
  height: 330px;
  flex: 0 0 330px;
}

.panel--jobs {
  flex: 1;
}

.panel-title {
  margin: 0 0 10px;
  font-size: 18px;
  font-weight: 600;
  color: #cfe6ff;
  letter-spacing: 1px;
}

.chart {
  width: 100%;
}

.chart--pie {
  height: 270px;
}

.chart--trend {
  flex: 1;
  min-height: 0;
}

.chart--jobs {
  flex: 1;
  min-height: 220px;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.kpi-card {
  padding: 16px 18px;
  border-radius: 14px;
  background: linear-gradient(150deg, rgba(32, 92, 150, 0.55), rgba(14, 40, 70, 0.65));
  border: 1px solid rgba(80, 155, 220, 0.3);
}

.kpi-card p {
  margin: 0 0 8px;
  color: #9db9d5;
  font-size: 15px;
}

.kpi-card strong {
  font-size: 40px;
  line-height: 1.1;
  color: #eaf6ff;
  font-variant-numeric: tabular-nums;
}

.kpi-card span {
  display: block;
  margin-top: 6px;
  color: #6f8eae;
  font-size: 13px;
}

.kpi-card--cyan strong { color: #5cd6e8; }
.kpi-card--green strong { color: #7fe0c3; }
.kpi-card--gold strong { color: #ffd666; }

.funnel {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding-top: 10px;
}

.funnel-row {
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.funnel-label {
  display: flex;
  justify-content: space-between;
  color: #bcd4ec;
  font-size: 15px;
}

.funnel-label strong {
  color: #7fd4ff;
  font-size: 18px;
}

.funnel-track {
  height: 16px;
  border-radius: 999px;
  background: rgba(70, 110, 150, 0.18);
  overflow: hidden;
}

.funnel-bar {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #1d65a6, #36cfc9);
  transition: width 0.4s ease;
}

.funnel-rate {
  color: #7898b7;
  font-size: 12px;
}

.keywords {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 16px;
  align-content: flex-start;
  padding: 8px 2px;
  min-height: 120px;
}

.keyword {
  color: #b9dcff;
  white-space: nowrap;
}

.keyword em {
  margin-left: 5px;
  font-style: normal;
  font-size: 12px;
  color: #5f86ab;
}

.rec-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.rec-item {
  padding: 14px;
  border-radius: 10px;
  background: rgba(35, 80, 125, 0.28);
  border: 1px solid rgba(80, 140, 195, 0.22);
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.rec-item span {
  color: #8faecc;
  font-size: 13px;
}

.rec-item strong {
  font-size: 28px;
  color: #d9efff;
}

.rec-item--accent {
  border-color: rgba(54, 207, 201, 0.4);
}

.rec-item--accent strong {
  color: #36cfc9;
}

.rec-tip {
  margin-top: 14px;
  color: #6787a6;
  font-size: 12px;
  line-height: 1.7;
}

.meta-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.meta-list li {
  display: flex;
  justify-content: space-between;
  color: #8faecc;
  font-size: 14px;
}

.meta-list b {
  color: #d3e8fa;
  font-weight: 600;
}

.meta-list b.ok { color: #7fe0c3; }
.meta-list b.warn { color: #ffc069; }

.empty-mini {
  color: #63819f;
  font-size: 14px;
  text-align: center;
  padding: 30px 0;
}
</style>
