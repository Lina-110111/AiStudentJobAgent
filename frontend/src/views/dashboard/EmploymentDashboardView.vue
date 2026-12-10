<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElAlert, ElDatePicker, ElEmpty, ElTag } from 'element-plus'
import type { EChartsOption } from 'echarts'

import { dashboardApi } from '@/api/dashboard'
import AppButton from '@/components/common/AppButton.vue'
import AppChart from '@/components/charts/AppChart.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import type {
  ApplicationTrendData,
  DashboardOverview,
  EmploymentRateData,
  IndustryDistributionData,
  SalaryAnalysisData
} from '@/types/dashboard'

const loading = ref(false)
const dateRange = ref<[string, string] | null>(null)

const overview = ref<DashboardOverview | null>(null)
const rateData = ref<EmploymentRateData | null>(null)
const industryData = ref<IndustryDistributionData | null>(null)
const salaryData = ref<SalaryAnalysisData | null>(null)
const trendData = ref<ApplicationTrendData | null>(null)

const demoData = computed(
  () =>
    overview.value?.demoData ||
    rateData.value?.demoData ||
    industryData.value?.demoData ||
    salaryData.value?.demoData ||
    trendData.value?.demoData ||
    false
)

const employmentRateText = computed(() =>
  overview.value ? `${overview.value.employmentRate.toFixed(2)}%` : '-'
)
const averageSalaryText = computed(() => {
  const value = overview.value?.averageSalary
  return value === null || value === undefined ? '-' : `${Number(value).toFixed(0)} 元`
})

const employmentOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'item' },
  legend: { bottom: 0 },
  series: [
    {
      name: '就业状态分布',
      type: 'pie',
      radius: ['42%', '68%'],
      avoidLabelOverlap: true,
      label: { formatter: '{b}: {c}' },
      data: (rateData.value?.distribution ?? []).map((item) => ({
        name: item.name,
        value: item.value
      }))
    }
  ]
}))

const industryOption = computed<EChartsOption>(() => {
  const items = industryData.value?.items ?? []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 60, right: 24, top: 24, bottom: 60 },
    xAxis: {
      type: 'category',
      data: items.map((item) => item.name),
      axisLabel: { interval: 0, rotate: 24 }
    },
    yAxis: { type: 'value', name: '人数' },
    series: [
      {
        name: '就业人数',
        type: 'bar',
        barMaxWidth: 36,
        itemStyle: { color: '#1f5f99' },
        data: items.map((item) => item.value)
      }
    ]
  }
})

const salaryRangeOption = computed<EChartsOption>(() => {
  const items = salaryData.value?.salaryRanges ?? []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 60, right: 24, top: 24, bottom: 48 },
    xAxis: { type: 'category', data: items.map((item) => item.name) },
    yAxis: { type: 'value', name: '人数' },
    series: [
      {
        name: '薪资区间人数',
        type: 'bar',
        barMaxWidth: 36,
        itemStyle: { color: '#3f8ac9' },
        data: items.map((item) => item.value)
      }
    ]
  }
})

const industrySalaryOption = computed<EChartsOption>(() => {
  const items = salaryData.value?.industrySalaries ?? []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 60, right: 24, top: 24, bottom: 60 },
    xAxis: {
      type: 'category',
      data: items.map((item) => item.industry),
      axisLabel: { interval: 0, rotate: 24 }
    },
    yAxis: { type: 'value', name: '元' },
    series: [
      {
        name: '平均月薪',
        type: 'bar',
        barMaxWidth: 36,
        itemStyle: { color: '#7cb3d9' },
        data: items.map((item) => Number(item.averageSalary))
      }
    ]
  }
})

const trendOption = computed<EChartsOption>(() => {
  const points = trendData.value?.points ?? []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 60, right: 24, top: 24, bottom: 48 },
    xAxis: { type: 'category', data: points.map((point) => point.month) },
    yAxis: { type: 'value', name: '数量' },
    series: [
      {
        name: trendData.value?.metric ?? '趋势',
        type: 'line',
        smooth: true,
        areaStyle: { opacity: 0.12 },
        itemStyle: { color: '#1f5f99' },
        data: points.map((point) => point.total)
      }
    ]
  }
})

function buildParams() {
  if (!dateRange.value) {
    return {}
  }
  return {
    startDate: dateRange.value[0],
    endDate: dateRange.value[1]
  }
}

async function loadAll() {
  loading.value = true
  try {
    const params = buildParams()
    const [overviewResult, rateResult, industryResult, salaryResult, trendResult] =
      await Promise.all([
        dashboardApi.overview(params),
        dashboardApi.employmentRate(params),
        dashboardApi.industryDistribution(params),
        dashboardApi.salaryAnalysis(params),
        dashboardApi.applicationTrend(params)
      ])
    overview.value = overviewResult
    rateData.value = rateResult
    industryData.value = industryResult
    salaryData.value = salaryResult
    trendData.value = trendResult
  } finally {
    loading.value = false
  }
}

function resetRange() {
  dateRange.value = null
  void loadAll()
}

onMounted(loadAll)
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="就业数据看板"
      description="基于学生就业记录聚合展示就业率、行业分布、薪资水平和趋势。统计范围受当前账号数据权限限制，演示数据会明确标注。"
    >
      <template #actions>
        <AppButton :loading="loading" @click="loadAll">刷新数据</AppButton>
      </template>
    </AppPageHeader>

    <div class="dashboard-toolbar">
      <ElDatePicker
        v-model="dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        range-separator="至"
        @change="loadAll"
      />
      <AppButton @click="resetRange">重置时间</AppButton>
      <ElTag v-if="demoData" type="warning" effect="light">演示数据</ElTag>
      <ElTag v-else type="success" effect="light">真实数据</ElTag>
    </div>

    <ElAlert
      v-if="demoData"
      class="dashboard-alert"
      type="warning"
      show-icon
      :closable="false"
      title="当前展示演示数据"
      description="未获取到数据权限范围内的真实就业记录，看板使用标记为 is_demo=1 的演示数据，仅用于功能演示，不代表真实就业统计。"
    />

    <section class="stat-grid">
      <div class="stat-card">
        <p class="stat-card__label">纳入统计记录</p>
        <p class="stat-card__value">{{ overview?.totalRecords ?? 0 }}</p>
        <p class="stat-card__hint">条学生就业记录</p>
      </div>
      <div class="stat-card">
        <p class="stat-card__label">就业率</p>
        <p class="stat-card__value">{{ employmentRateText }}</p>
        <p class="stat-card__hint">
          落实人数 {{ overview?.employmentTotal ?? 0 }} / {{ overview?.totalRecords ?? 0 }}
        </p>
      </div>
      <div class="stat-card">
        <p class="stat-card__label">平均月薪</p>
        <p class="stat-card__value">{{ averageSalaryText }}</p>
        <p class="stat-card__hint">仅统计已填写的薪资记录</p>
      </div>
      <div class="stat-card">
        <p class="stat-card__label">升学 / 未就业</p>
        <p class="stat-card__value">
          {{ overview?.furtherStudyCount ?? 0 }} / {{ overview?.unemployedCount ?? 0 }}
        </p>
        <p class="stat-card__hint">升学人数 / 未就业人数</p>
      </div>
    </section>

    <p class="dashboard-note">
      {{ overview?.rateDefinition || '就业率 =（已就业 + 灵活就业 + 自主创业）/ 纳入统计的就业记录数' }}
    </p>
    <p class="dashboard-note">{{ overview?.scopeDescription }}</p>

    <section class="chart-grid">
      <div class="chart-card">
        <h3 class="chart-card__title">就业状态分布</h3>
        <AppChart v-if="rateData?.distribution.length" :option="employmentOption" :loading="loading" height="320px" />
        <ElEmpty v-else description="暂无就业状态数据" :image-size="80" />
      </div>
      <div class="chart-card">
        <h3 class="chart-card__title">行业分布</h3>
        <AppChart v-if="industryData?.items.length" :option="industryOption" :loading="loading" height="320px" />
        <ElEmpty v-else description="暂无行业分布数据" :image-size="80" />
      </div>
      <div class="chart-card">
        <h3 class="chart-card__title">薪资区间分布</h3>
        <AppChart v-if="salaryData?.salaryRanges.length" :option="salaryRangeOption" :loading="loading" height="320px" />
        <ElEmpty v-else description="暂无薪资区间数据" :image-size="80" />
      </div>
      <div class="chart-card">
        <h3 class="chart-card__title">行业平均月薪</h3>
        <AppChart v-if="salaryData?.industrySalaries.length" :option="industrySalaryOption" :loading="loading" height="320px" />
        <ElEmpty v-else description="暂无行业薪资数据" :image-size="80" />
      </div>
      <div class="chart-card chart-card--wide">
        <h3 class="chart-card__title">
          {{ trendData?.metric || '岗位申请趋势' }}
        </h3>
        <AppChart v-if="trendData?.points.length" :option="trendOption" :loading="loading" height="320px" />
        <ElEmpty v-else description="暂无趋势数据" :image-size="80" />
        <p v-if="trendData?.notice" class="chart-card__notice">{{ trendData.notice }}</p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.dashboard-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  margin-bottom: 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.dashboard-alert {
  margin-bottom: 16px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.stat-card {
  padding: 18px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.stat-card__label {
  margin: 0;
  color: var(--app-text-secondary);
  font-size: 13px;
}

.stat-card__value {
  margin: 8px 0 4px;
  color: #182230;
  font-size: 28px;
  font-weight: 600;
}

.stat-card__hint {
  margin: 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.dashboard-note {
  margin: 8px 0 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.chart-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-top: 16px;
}

.chart-card {
  padding: 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.chart-card--wide {
  grid-column: span 2;
}

.chart-card__title {
  margin: 0 0 8px;
  color: #182230;
  font-size: 15px;
}

.chart-card__notice {
  margin: 8px 0 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}

@media (max-width: 1000px) {
  .stat-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .chart-grid {
    grid-template-columns: 1fr;
  }

  .chart-card--wide {
    grid-column: span 1;
  }
}
</style>
