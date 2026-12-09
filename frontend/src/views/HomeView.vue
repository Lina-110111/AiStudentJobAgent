<script setup lang="ts">
import { computed, ref } from 'vue'
import { Connection, Refresh } from '@element-plus/icons-vue'
import {
  ElAlert,
  ElCard,
  ElDescriptions,
  ElDescriptionsItem,
  ElIcon,
  ElMessage
} from 'element-plus'
import type { EChartsOption } from 'echarts'

import { healthApi } from '@/api/health'
import AppButton from '@/components/common/AppButton.vue'
import AppChart from '@/components/charts/AppChart.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import type { HealthData } from '@/types/api'

const loading = ref(false)
const health = ref<HealthData | null>(null)
const healthError = ref('')

const statusOptions = {
  UP: { label: '后端运行正常', type: 'success' as const },
  DOWN: { label: '后端不可用', type: 'danger' as const },
  UNKNOWN: { label: '尚未检查', type: 'info' as const }
}

const status = computed(() => health.value?.status ?? (healthError.value ? 'DOWN' : 'UNKNOWN'))

const foundationChartOption: EChartsOption = {
  title: {
    text: '公共基础工程',
    subtext: '组件演示数据，不是业务统计',
    left: 'center',
    textStyle: { fontSize: 16, color: '#182230' },
    subtextStyle: { color: '#667085' }
  },
  tooltip: { trigger: 'axis' },
  grid: { left: 44, right: 20, top: 76, bottom: 36 },
  xAxis: {
    type: 'category',
    data: ['后端', '前端', '接口', '数据库']
  },
  yAxis: {
    type: 'value',
    max: 4,
    splitNumber: 4
  },
  series: [
    {
      type: 'bar',
      data: [1, 1, 1, 1],
      barWidth: 36,
      itemStyle: { color: '#2f6ea5', borderRadius: [4, 4, 0, 0] }
    }
  ]
}

async function checkBackend() {
  loading.value = true
  healthError.value = ''
  try {
    health.value = await healthApi.check()
    ElMessage.success('后端连接正常')
  } catch (error) {
    health.value = null
    healthError.value = error instanceof Error ? error.message : '后端连接失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="AiStudentJobAgent 基础工程"
      description="当前页面用于验证前后端基础联调、统一响应、公共组件和前端工程配置。六大业务模块尚未开发。"
    >
      <template #actions>
        <AppButton type="primary" :icon="Refresh" :loading="loading" @click="checkBackend">
          检查后端
        </AppButton>
      </template>
    </AppPageHeader>

    <el-alert
      class="foundation-notice"
      title="当前阶段仅完成公共基础工程，不代表业务功能已经实现。"
      type="info"
      :closable="false"
      show-icon
    />

    <div class="foundation-grid responsive-grid">
      <el-card shadow="never" class="section-card">
        <template #header>
          <div class="card-heading">
            <span>后端健康检查</span>
            <AppStatusTag :status="status" :options="statusOptions" />
          </div>
        </template>

        <el-descriptions v-if="health" :column="1" border>
          <el-descriptions-item label="服务">{{ health.service }}</el-descriptions-item>
          <el-descriptions-item label="版本">{{ health.version }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ health.status }}</el-descriptions-item>
          <el-descriptions-item label="响应时间">{{ health.time }}</el-descriptions-item>
        </el-descriptions>

        <div v-else class="empty-state">
          <el-icon :size="32"><Connection /></el-icon>
          <p>{{ healthError || '点击“检查后端”验证前后端基础联调。' }}</p>
        </div>
      </el-card>

      <el-card shadow="never" class="section-card">
        <template #header>
          <div class="card-heading"><span>统一技术栈</span></div>
        </template>
        <div class="tech-list">
          <span>Vue 3 + TypeScript</span>
          <span>Element Plus + ECharts</span>
          <span>Spring Boot 3.5.x</span>
          <span>Spring Security + JWT</span>
          <span>MyBatis-Plus + MySQL 8</span>
        </div>
      </el-card>
    </div>

    <el-card shadow="never" class="section-card chart-card">
      <AppChart :option="foundationChartOption" height="300px" />
    </el-card>
  </div>
</template>

<style scoped>
.foundation-notice {
  margin-bottom: 18px;
}

.foundation-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.3fr) minmax(280px, 0.7fr);
  gap: 18px;
  margin-bottom: 18px;
}

.card-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
}

.empty-state {
  display: grid;
  min-height: 190px;
  place-items: center;
  align-content: center;
  color: var(--app-text-secondary);
  text-align: center;
}

.empty-state p {
  max-width: 360px;
  line-height: 1.7;
}

.tech-list {
  display: grid;
  gap: 10px;
}

.tech-list span {
  padding: 10px 12px;
  border-left: 3px solid var(--app-primary);
  background: var(--app-primary-soft);
  color: #344054;
  font-size: 14px;
}

.chart-card {
  margin-bottom: 24px;
}
</style>
