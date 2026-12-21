<!--
  【AI 面试训练模块】面试报告页
  功能：展示训练报告：四维得分柱状图、平均分、汇总建议与逐题作答明细。
  逻辑：用 ECharts 渲染逻辑性/完整性/表达力/综合得分，逐题表格展示答案与评语，未评分题目显示占位提示。
-->

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { EChartsOption } from 'echarts'
import { ElEmpty, ElTable, ElTableColumn, ElTag } from 'element-plus'

import { interviewApi } from '@/api/interview'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppChart from '@/components/charts/AppChart.vue'
import {
  INTERVIEW_SCENE_LABELS,
  INTERVIEW_STATUS_OPTIONS,
  type InterviewReport,
  type QuestionReportItem
} from '@/types/interview'

const route = useRoute()
const router = useRouter()

const sessionId = computed(() => Number(route.params.id))
const loading = ref(false)
const report = ref<InterviewReport | null>(null)

const sceneLabel = computed(() =>
  report.value ? INTERVIEW_SCENE_LABELS[report.value.sceneType] : ''
)

const chartOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: 'axis' },
  grid: { left: 48, right: 24, top: 24, bottom: 32 },
  xAxis: {
    type: 'category',
    data: ['逻辑性', '完整性', '表达力', '综合得分'],
    axisTick: { show: false }
  },
  yAxis: { type: 'value', max: 100, splitLine: { lineStyle: { type: 'dashed' } } },
  series: [
    {
      type: 'bar',
      barWidth: 46,
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#1f5f99' },
      label: { show: true, position: 'top', formatter: '{c}' },
      data: [
        Number(report.value?.logicScore ?? 0),
        Number(report.value?.completenessScore ?? 0),
        Number(report.value?.expressionScore ?? 0),
        Number(report.value?.totalScore ?? 0)
      ]
    }
  ]
}))

async function load() {
  if (!sessionId.value) {
    return
  }
  loading.value = true
  try {
    report.value = await interviewApi.report(sessionId.value)
  } finally {
    loading.value = false
  }
}

function scoreText(value: number | null) {
  return value === null || value === undefined ? '-' : String(value)
}

function sourceLabel(row: QuestionReportItem) {
  if (!row.sourceType) {
    return '未评分'
  }
  return row.sourceType === 'AI' ? 'AI' : '规则'
}

onMounted(load)
</script>

<template>
  <section v-loading="loading">
    <AppPageHeader
      title="面试训练报告"
      :description="report ? `${sceneLabel}${report.position ? ` · ${report.position}` : ''} · 共 ${report.questionCount} 题，已评分 ${report.evaluatedCount} 题` : '查看本次训练的三维评分、逐题回顾与改进建议。'"
      show-back
      @back="router.push({ name: 'interview-history' })"
    >
      <template #actions>
        <el-tag
          v-if="report"
          :type="INTERVIEW_STATUS_OPTIONS[report.status].type"
          effect="light"
        >
          {{ INTERVIEW_STATUS_OPTIONS[report.status].label }}
        </el-tag>
        <AppButton type="primary" plain @click="router.push({ name: 'interview-create' })">
          再练一次
        </AppButton>
      </template>
    </AppPageHeader>

    <el-empty
      v-if="!loading && report && report.evaluatedCount === 0"
      description="本次训练还没有评分记录，请先完成作答并提交评分"
    >
      <AppButton
        type="primary"
        @click="router.push({ name: 'interview-room', params: { id: sessionId } })"
      >
        去作答
      </AppButton>
    </el-empty>

    <template v-else-if="report">
      <div class="report-grid">
        <div class="report-card report-card--score">
          <span class="report-card__label">综合得分</span>
          <span class="report-card__value">{{ scoreText(report.totalScore) }}</span>
          <span class="report-card__hint">
            已评分 {{ report.evaluatedCount }} / {{ report.questionCount }} 题
          </span>
        </div>
        <div class="report-card">
          <span class="report-card__label">逻辑性</span>
          <span class="report-card__value">{{ scoreText(report.logicScore) }}</span>
        </div>
        <div class="report-card">
          <span class="report-card__label">完整性</span>
          <span class="report-card__value">{{ scoreText(report.completenessScore) }}</span>
        </div>
        <div class="report-card">
          <span class="report-card__label">表达力</span>
          <span class="report-card__value">{{ scoreText(report.expressionScore) }}</span>
        </div>
      </div>

      <div class="report-panel">
        <h3 class="report-panel__title">三维评分对比</h3>
        <AppChart :option="chartOption" height="300px" />
      </div>

      <div v-if="report.suggestions.length" class="report-panel">
        <h3 class="report-panel__title">改进建议</h3>
        <ul class="suggestion-list">
          <li v-for="item in report.suggestions" :key="item">{{ item }}</li>
        </ul>
      </div>

      <div class="report-panel">
        <h3 class="report-panel__title">逐题回顾</h3>
        <el-table :data="report.questions" stripe border>
          <el-table-column prop="questionOrder" label="题号" width="70" align="center" />
          <el-table-column prop="questionContent" label="面试问题" min-width="220" show-overflow-tooltip />
          <el-table-column label="我的回答" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              {{ row.answerContent || '未作答' }}
            </template>
          </el-table-column>
          <el-table-column label="综合得分" width="100" align="center">
            <template #default="{ row }">{{ scoreText(row.totalScore) }}</template>
          </el-table-column>
          <el-table-column label="评分来源" width="100" align="center">
            <template #default="{ row }">
              <el-tag
                size="small"
                effect="plain"
                :type="row.sourceType === 'AI' ? 'success' : 'info'"
              >
                {{ sourceLabel(row) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="评价与建议" min-width="260">
            <template #default="{ row }">
              <div v-if="row.evaluation" class="cell-text">{{ row.evaluation }}</div>
              <div v-if="row.suggestions" class="cell-text cell-text--muted">
                {{ row.suggestions }}
              </div>
              <span v-if="!row.evaluation && !row.suggestions">-</span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </template>
  </section>
</template>

<style scoped>
.report-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 20px;
}

.report-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 18px 20px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.report-card--score {
  background: linear-gradient(135deg, #1f5f99, #2f80c9);
  border-color: transparent;
}

.report-card--score .report-card__label,
.report-card--score .report-card__hint {
  color: rgba(255, 255, 255, 0.82);
}

.report-card--score .report-card__value {
  color: #fff;
}

.report-card__label {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.report-card__value {
  color: #182230;
  font-size: 30px;
  font-weight: 700;
  line-height: 1.1;
}

.report-card__hint {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.report-panel {
  margin-bottom: 20px;
  padding: 18px 20px 22px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.report-panel__title {
  margin: 0 0 14px;
  color: #182230;
  font-size: 16px;
}

.suggestion-list {
  margin: 0;
  padding-left: 20px;
  color: #344054;
  font-size: 14px;
  line-height: 2;
}

.cell-text {
  color: #344054;
  font-size: 13px;
  line-height: 1.6;
}

.cell-text--muted {
  margin-top: 4px;
  color: var(--app-text-secondary);
}

@media (max-width: 900px) {
  .report-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
