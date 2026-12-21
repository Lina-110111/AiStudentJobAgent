<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAlert,
  ElButton,
  ElEmpty,
  ElTag,
  ElTooltip
} from 'element-plus'

import { dashboardApi } from '@/api/dashboard'
import { useAuthStore } from '@/stores/auth'
import type { PersonalDashboard } from '@/types/dashboard'

const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const data = ref<PersonalDashboard | null>(null)
const errorMessage = ref('')

const canViewScreen = computed(() =>
  authStore.hasPermission('page.dashboard.screen')
)
const canRecommend = computed(() =>
  authStore.hasPermission('page.job.recommend')
)

const scopeTagType = computed(() => {
  switch (data.value?.scopeType) {
    case 'SELF':
      return 'primary'
    case 'COUNSELOR':
      return 'warning'
    case 'COLLEGE_ADMIN':
      return 'success'
    default:
      return 'info'
  }
})

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    data.value = await dashboardApi.personal()
  } catch (error) {
    errorMessage.value =
      error instanceof Error ? error.message : '个人数据加载失败'
  } finally {
    loading.value = false
  }
}

function openScreen() {
  void router.push('/screen/employment')
}

function openRecommend() {
  void router.push('/jobs/recommendations')
}

function formatCount(count: number | null, available: boolean) {
  if (!available || count === null || count === undefined) {
    return '—'
  }
  return String(count)
}

function formatSalary(value?: number | null) {
  if (value === null || value === undefined) {
    return '暂未填写'
  }
  return `${Number(value).toLocaleString('zh-CN')} 元/月`
}

function formatRate(rate: number) {
  return `${Number(rate || 0).toFixed(1)}%`
}

onMounted(load)
</script>

<template>
  <div class="personal-page">
    <header class="page-header">
      <div>
        <h2 class="page-title">我的就业数据</h2>
        <p class="page-subtitle">
          仅展示当前账号数据权限范围内的真实简历、岗位申请、面试、实习与就业记录，不回退全校演示数据。
        </p>
      </div>
      <div class="header-actions">
        <ElButton v-if="canRecommend" @click="openRecommend">智能岗位推荐</ElButton>
        <ElButton v-if="canViewScreen" type="primary" @click="openScreen">
          打开实时大屏
        </ElButton>
        <ElButton :loading="loading" @click="load">刷新</ElButton>
      </div>
    </header>

    <p v-if="errorMessage" class="error-text">{{ errorMessage }}</p>

    <template v-else-if="data">
      <div class="scope-bar">
        <ElTag :type="scopeTagType" effect="light">{{ data.scopeType }}</ElTag>
        <span class="scope-text">{{ data.scopeDescription }}</span>
        <ElTag type="success" effect="plain">{{ data.dataMode }} · 真实数据</ElTag>
        <span v-if="data.studentCount > 1" class="student-count">
          覆盖学生 {{ data.studentCount }} 人
        </span>
      </div>

      <ElAlert
        v-if="data.notice"
        class="notice"
        type="info"
        show-icon
        :closable="false"
        :title="data.notice"
      />

      <section class="module-grid">
        <ElTooltip
          v-for="module in data.modules"
          :key="module.key"
          :disabled="!module.note"
          :content="module.note || ''"
          placement="top"
        >
          <div class="module-card" :class="{ 'module-card--off': !module.available }">
            <div class="module-card__top">
              <span class="module-card__label">{{ module.label }}</span>
              <ElTag
                :type="module.available ? 'success' : 'info'"
                size="small"
                effect="plain"
              >
                {{ module.available ? '已接入' : '未开通' }}
              </ElTag>
            </div>
            <p class="module-card__value">
              {{ formatCount(module.count, module.available) }}
            </p>
            <p class="module-card__hint">
              {{ module.available ? '数据范围内记录数' : (module.note || '模块数据表暂不可用') }}
            </p>
          </div>
        </ElTooltip>
      </section>

      <section class="employment-panel">
        <div class="panel-head">
          <h3>就业记录概览</h3>
          <span class="rate-definition">{{ data.employment.rateDefinition }}</span>
        </div>
        <div class="employment-grid">
          <div class="employment-item">
            <span class="employment-item__label">就业记录</span>
            <strong>{{ data.employment.recordCount }}</strong>
          </div>
          <div class="employment-item">
            <span class="employment-item__label">已就业人数</span>
            <strong>{{ data.employment.employedCount }}</strong>
          </div>
          <div class="employment-item">
            <span class="employment-item__label">就业率</span>
            <strong class="accent">{{ formatRate(data.employment.employmentRate) }}</strong>
          </div>
          <div class="employment-item">
            <span class="employment-item__label">平均薪资</span>
            <strong>{{ formatSalary(data.employment.averageSalary) }}</strong>
          </div>
        </div>

        <ElEmpty
          v-if="data.employment.recordCount === 0"
          description="数据范围内暂无就业记录"
          :image-size="72"
        />
      </section>
    </template>

    <div v-else-if="loading" class="loading-box">数据加载中…</div>
  </div>
</template>

<style scoped>
.personal-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.page-title {
  margin: 0 0 6px;
  font-size: 22px;
  color: #16324f;
}

.page-subtitle {
  margin: 0;
  max-width: 720px;
  color: #6b7d92;
  font-size: 13px;
  line-height: 1.7;
}

.header-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.scope-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 12px;
  flex-wrap: wrap;
}

.scope-text {
  color: #33475f;
  font-size: 14px;
}

.student-count {
  margin-left: auto;
  color: #1f5f99;
  font-weight: 600;
  font-size: 13px;
}

.notice {
  border-radius: 10px;
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 14px;
}

.module-card {
  padding: 18px;
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 14px;
  transition: box-shadow 0.2s ease, transform 0.2s ease;
  cursor: default;
}

.module-card:hover {
  box-shadow: 0 10px 28px rgba(31, 95, 153, 0.1);
  transform: translateY(-2px);
}

.module-card--off {
  background: #f7f9fc;
}

.module-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.module-card__label {
  color: #5b6d82;
  font-size: 14px;
}

.module-card__value {
  margin: 14px 0 6px;
  font-size: 34px;
  font-weight: 700;
  color: #16324f;
  line-height: 1;
}

.module-card--off .module-card__value {
  color: #9aa9ba;
}

.module-card__hint {
  margin: 0;
  color: #8a99aa;
  font-size: 12px;
  line-height: 1.5;
}

.employment-panel {
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 14px;
  padding: 20px 22px;
}

.panel-head {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.panel-head h3 {
  margin: 0;
  color: #16324f;
}

.rate-definition {
  color: #8a99aa;
  font-size: 12px;
}

.employment-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 12px;
}

.employment-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 16px;
  background: linear-gradient(135deg, #f3f8fd, #eef4fa);
  border-radius: 10px;
}

.employment-item__label {
  color: #6b7d92;
  font-size: 12px;
}

.employment-item strong {
  font-size: 22px;
  color: #16324f;
}

.employment-item strong.accent {
  color: #1f7a5a;
}

.loading-box,
.error-text {
  padding: 40px;
  text-align: center;
  color: #6b7d92;
  background: #fff;
  border-radius: 12px;
}

.error-text {
  color: #c0392b;
}
</style>
