<!--
  【实时通信与消息队列模块】通知中心页
  功能：展示通知列表，支持未读筛选、标记已读，并实时接收新通知；管理员可查看消息积压并重投失败消息。
  逻辑：页面加载时连接 WebSocket，新通知到达即插入列表并刷新未读数；切换未读开关或分页重新查询；运维卡片仅对 api.notification.ops 权限展示。
-->

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import {
  ElButton,
  ElCard,
  ElEmpty,
  ElLoading,
  ElMessage,
  ElPagination,
  ElSwitch,
  ElTable,
  ElTableColumn,
  ElTag
} from 'element-plus'

import { notificationApi } from '@/api/notification'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import { useNotificationSocket } from '@/composables/useNotificationSocket'
import { useAuthStore } from '@/stores/auth'
import type { NotificationItem, NotificationOpsStatus } from '@/types/notification'

const authStore = useAuthStore()
const socket = useNotificationSocket()
const vLoading = ElLoading.directive
const canManageOps = computed(() => authStore.hasPermission('api.notification.ops'))
const notifications = ref<NotificationItem[]>([])
const loading = ref(false)
const onlyUnread = ref(false)
const pagination = reactive({ page: 1, size: 10, total: 0 })
const ops = ref<NotificationOpsStatus | null>(null)
let unsubscribe: (() => void) | undefined

const statusLabel = computed(() => ({
  IDLE: '未连接',
  CONNECTING: '正在握手',
  OPEN: '实时连接正常',
  RECONNECTING: '等待重连',
  CLOSED: '已断开'
}[socket.state.status]))
const statusType = computed(() => {
  if (socket.state.status === 'OPEN') return 'success'
  if (socket.state.status === 'RECONNECTING') return 'warning'
  if (socket.state.status === 'CONNECTING') return 'primary'
  return 'info'
})

function formatTime(value?: string | null) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value.replace('T', ' ') : date.toLocaleString('zh-CN', { hour12: false })
}

async function loadNotifications() {
  loading.value = true
  try {
    const result = await notificationApi.page({
      page: pagination.page,
      size: pagination.size,
      onlyUnread: onlyUnread.value
    })
    notifications.value = result.records
    pagination.total = result.total
  } finally {
    loading.value = false
  }
}

async function loadOps() {
  if (canManageOps.value) ops.value = await notificationApi.opsStatus()
}

function receiveRealtime(item: NotificationItem) {
  item.deliveredAt = new Date().toISOString()
  if (!notifications.value.some((existing) => existing.eventId === item.eventId)) {
    if (pagination.page === 1) notifications.value.unshift(item)
    pagination.total += 1
    if (notifications.value.length > pagination.size) notifications.value.pop()
  }
  ElMessage({ type: 'success', message: item.title, grouping: true })
}

async function markRead(item: NotificationItem) {
  if (item.readAt) return
  await notificationApi.markRead(item.eventId)
  item.readAt = new Date().toISOString()
  if (onlyUnread.value) await loadNotifications()
}

async function markAllRead() {
  const result = await notificationApi.markAllRead()
  ElMessage.success(`已将 ${result.count} 条通知标记为已读`)
  await loadNotifications()
}

async function retryFailed() {
  const result = await notificationApi.retryFailed()
  ElMessage.success(`已重新入队 ${result.count} 条失败消息`)
  await loadOps()
}

function changePage(page: number) {
  pagination.page = page
  void loadNotifications()
}

watch(onlyUnread, () => {
  pagination.page = 1
  void loadNotifications()
})
watch(() => socket.state.status, (status, previous) => {
  if (status === 'OPEN' && previous !== 'OPEN') {
    void loadNotifications()
    void loadOps()
  }
})

onMounted(() => {
  unsubscribe = socket.subscribe(receiveRealtime)
  void socket.connect()
  void loadNotifications()
  void loadOps()
})
onBeforeUnmount(() => unsubscribe?.())
</script>

<template>
  <div class="notification-page">
    <AppPageHeader
      title="实时消息通知"
      description="Kafka 异步投递，WebSocket 实时推送；通知先持久化，离线后重连补发，客户端 ACK 确认。"
    />

    <el-card class="connection-card" shadow="never">
      <div class="connection-grid">
        <div class="connection-item">
          <span>真实连接状态</span>
          <el-tag :type="statusType">{{ statusLabel }}</el-tag>
        </div>
        <div class="connection-item">
          <span>应用层心跳延迟</span>
          <strong>{{ socket.state.latencyMs == null ? '等待 PONG' : `${socket.state.latencyMs} ms` }}</strong>
        </div>
        <div class="connection-item">
          <span>累计重连次数</span>
          <strong>{{ socket.state.reconnectCount }}</strong>
        </div>
        <div class="connection-item">
          <span>下次重连退避</span>
          <strong>{{ socket.state.retryDelayMs ? `${socket.state.retryDelayMs / 1000} 秒` : '—' }}</strong>
        </div>
      </div>
      <p v-if="socket.state.lastError" class="connection-error">{{ socket.state.lastError }}</p>
      <p class="connection-tip">每 15 秒发送 PING；断线按 1、2、4…30 秒指数退避。可断开后端后恢复，观察状态与离线通知补发。</p>
      <div class="connection-actions">
        <el-button @click="socket.reconnect">重新连接</el-button>
        <el-button @click="loadNotifications">刷新通知</el-button>
        <el-button type="primary" :disabled="pagination.total === 0" @click="markAllRead">全部已读</el-button>
        <el-switch v-model="onlyUnread" active-text="仅看未读" />
      </div>
    </el-card>

    <el-card v-if="canManageOps && ops" class="ops-card" shadow="never">
      <template #header>
        <div class="ops-header">
          <strong>Kafka / Outbox 堆积治理</strong>
          <el-button size="small" @click="loadOps">刷新状态</el-button>
        </div>
      </template>
      <div class="ops-grid">
        <span>待投递 <strong>{{ ops.pendingCount }}</strong></span>
        <span>发送中 <strong>{{ ops.sendingCount }}</strong></span>
        <span>失败待治理 <strong class="danger">{{ ops.failedCount }}</strong></span>
        <span>最早积压 {{ formatTime(ops.oldestPendingAt) }}</span>
      </div>
      <el-button
        size="small"
        type="warning"
        :disabled="ops.failedCount === 0"
        @click="retryFailed"
      >失败消息重新入队</el-button>
    </el-card>

    <el-card shadow="never">
      <div v-loading="loading" class="notification-table">
        <el-table :data="notifications" row-key="eventId" :row-class-name="({ row }) => row.readAt ? '' : 'unread-row'">
          <el-table-column label="通知" min-width="280">
            <template #default="{ row }">
              <div class="notification-title">
                <span class="unread-dot" :class="{ hidden: row.readAt }" />
                <strong>{{ row.title }}</strong>
              </div>
              <p class="notification-content">{{ row.content }}</p>
            </template>
          </el-table-column>
          <el-table-column prop="bizType" label="业务" width="120" />
          <el-table-column label="时间" width="180">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="投递确认" width="110">
            <template #default="{ row }">
              <el-tag :type="row.deliveredAt ? 'success' : 'info'" size="small">
                {{ row.deliveredAt ? '客户端已 ACK' : '待补发' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button v-if="!row.readAt" link type="primary" @click="markRead(row)">标记已读</el-button>
              <span v-else>已读</span>
            </template>
          </el-table-column>
          <template #empty><el-empty description="暂无通知" /></template>
        </el-table>
      </div>
      <el-pagination
        class="notification-pagination"
        background
        layout="total, prev, pager, next"
        :current-page="pagination.page"
        :page-size="pagination.size"
        :total="pagination.total"
        @current-change="changePage"
      />
    </el-card>
  </div>
</template>

<style scoped>
.notification-page { display: flex; flex-direction: column; gap: 16px; }
.connection-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 18px; }
.connection-item { display: flex; flex-direction: column; gap: 9px; color: #64748b; font-size: 13px; }
.connection-item strong { color: #193a5b; font-size: 16px; }
.connection-tip { margin: 16px 0 0; color: #64748b; font-size: 13px; }
.connection-error { margin: 14px 0 0; color: #c45656; }
.connection-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; margin-top: 16px; }
.ops-header { display: flex; align-items: center; justify-content: space-between; }
.ops-grid { display: flex; flex-wrap: wrap; gap: 28px; margin-bottom: 14px; color: #475569; }
.ops-grid strong { margin-left: 5px; color: #193a5b; }
.ops-grid .danger { color: #c45656; }
.notification-table { min-height: 180px; }
.notification-title { display: flex; align-items: center; gap: 8px; }
.notification-content { margin: 6px 0 0 16px; color: #64748b; white-space: normal; }
.unread-dot { width: 7px; height: 7px; border-radius: 50%; background: #409eff; }
.unread-dot.hidden { visibility: hidden; }
.notification-pagination { justify-content: flex-end; margin-top: 18px; }
:deep(.unread-row) { background: #f5faff; }
@media (max-width: 1000px) { .connection-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
