<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElEmpty, ElTag } from 'element-plus'

import { behaviorApi } from '@/api/behavior'
import { trackBehavior } from '@/composables/useBehaviorTracker'
import type { JobRecommendation, RecommendationResult } from '@/types/behavior'

const router = useRouter()
const loading = ref(false)
const result = ref<RecommendationResult | null>(null)

const isPersonalized = computed(
  () => result.value?.strategy === 'PERSONALIZED'
)

async function load() {
  loading.value = true
  try {
    result.value = await behaviorApi.recommendJobs(10)
  } finally {
    loading.value = false
  }
}

function formatSalary(job: JobRecommendation) {
  if (job.salaryMin === null || job.salaryMin === undefined) {
    return '薪资面议'
  }
  const min = Number(job.salaryMin)
  const max = job.salaryMax === null || job.salaryMax === undefined
    ? null
    : Number(job.salaryMax)
  const formatK = (value: number) =>
    value >= 1000 ? `${Math.round(value / 1000)}k` : String(value)
  return max ? `${formatK(min)}-${formatK(max)} 元/月` : `${formatK(min)} 元/月起`
}

function openJob(job: JobRecommendation) {
  // 推荐位点击事件：source=RECOMMEND 用于大屏统计推荐点击/转化。
  trackBehavior({
    eventType: 'CLICK_JOB',
    targetType: 'JOB',
    targetId: String(job.jobId),
    source: 'RECOMMEND',
    metadata: JSON.stringify({ batchNo: result.value?.batchNo ?? null })
  })
  // 岗位详情目前是岗位广场内的弹窗，先回到广场；点击会由服务端切面记录详情浏览。
  void router.push('/jobs')
}

onMounted(load)
</script>

<template>
  <div class="recommend-page">
    <header class="page-header">
      <div>
        <h2 class="page-title">智能岗位推荐</h2>
        <p class="page-subtitle">
          根据你近期的岗位浏览、搜索与投递行为实时计算兴趣特征并打分；行为不足时使用近期热门岗位兜底。
        </p>
      </div>
      <ElButton :loading="loading" type="primary" @click="load">换一批推荐</ElButton>
    </header>

    <div v-if="result" class="strategy-bar">
      <ElTag :type="isPersonalized ? 'success' : 'warning'" effect="light" size="large">
        {{ isPersonalized ? '行为个性化推荐' : '热门兜底推荐' }}
      </ElTag>
      <span class="strategy-text">
        {{
          isPersonalized
            ? '推荐分综合岗位类型、城市、搜索关键词与岗位热度计算。'
            : '当前行为特征较少，先按近 7 天岗位热度推荐；多浏览、搜索岗位后推荐会更精准。'
        }}
      </span>
      <span class="batch-no">批次 {{ result.batchNo }}</span>
    </div>

    <section v-if="result?.topInterests.length" class="interest-panel">
      <span class="interest-title">当前实时兴趣特征：</span>
      <ElTag
        v-for="interest in result.topInterests"
        :key="interest"
        class="interest-tag"
        type="primary"
        effect="plain"
      >
        {{ interest }}
      </ElTag>
    </section>

    <div v-if="loading && !result" class="loading-box">推荐计算中…</div>

    <ElEmpty
      v-else-if="result && result.items.length === 0"
      description="暂无可推荐的在招岗位，请先在岗位广场浏览或搜索"
    />

    <section v-else class="job-grid">
      <article
        v-for="job in result?.items"
        :key="job.jobId"
        class="job-card"
        @click="openJob(job)"
      >
        <div class="job-card__head">
          <h3 class="job-name">{{ job.jobName }}</h3>
          <div class="score">
            <span class="score__num">{{ Math.round(job.score) }}</span>
            <span class="score__label">匹配分</span>
          </div>
        </div>
        <p class="company">{{ job.companyName || '企业信息待补充' }}</p>
        <div class="meta-row">
          <ElTag v-if="job.city" size="small" effect="plain">{{ job.city }}</ElTag>
          <ElTag v-if="job.jobType" size="small" type="success" effect="plain">
            {{ job.jobType }}
          </ElTag>
          <ElTag v-if="job.educationRequirement" size="small" type="info" effect="plain">
            {{ job.educationRequirement }}
          </ElTag>
          <span class="salary">{{ formatSalary(job) }}</span>
        </div>
        <ul class="reason-list">
          <li v-for="(reason, index) in job.reasons" :key="index">{{ reason }}</li>
        </ul>
        <div class="score-bar">
          <div class="score-bar__inner" :style="{ width: `${Math.min(100, job.score)}%` }" />
        </div>
        <p class="cta">查看岗位 →</p>
      </article>
    </section>
  </div>
</template>

<style scoped>
.recommend-page {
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

.strategy-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px;
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 12px;
  flex-wrap: wrap;
}

.strategy-text {
  color: #5b6d82;
  font-size: 13px;
}

.batch-no {
  margin-left: auto;
  color: #9aa9ba;
  font-size: 12px;
}

.interest-panel {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 16px;
  background: #f3f8fd;
  border-radius: 12px;
  flex-wrap: wrap;
}

.interest-title {
  color: #33475f;
  font-size: 13px;
  font-weight: 600;
}

.interest-tag {
  margin: 0;
}

.job-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 16px;
}

.job-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 20px;
  background: #fff;
  border: 1px solid #e6edf5;
  border-radius: 14px;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.job-card:hover {
  transform: translateY(-3px);
  border-color: #9fc3e2;
  box-shadow: 0 14px 34px rgba(31, 95, 153, 0.14);
}

.job-card__head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
}

.job-name {
  margin: 0;
  font-size: 17px;
  color: #16324f;
  line-height: 1.4;
}

.score {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 52px;
}

.score__num {
  font-size: 24px;
  font-weight: 700;
  color: #1f5f99;
  line-height: 1;
}

.score__label {
  margin-top: 4px;
  font-size: 11px;
  color: #8a99aa;
}

.company {
  margin: 0;
  color: #5b6d82;
  font-size: 13px;
}

.meta-row {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.salary {
  margin-left: auto;
  color: #e07a2f;
  font-weight: 600;
  font-size: 13px;
}

.reason-list {
  margin: 2px 0 0;
  padding-left: 18px;
  color: #52677e;
  font-size: 12.5px;
  line-height: 1.7;
}

.score-bar {
  height: 6px;
  border-radius: 999px;
  background: #edf2f7;
  overflow: hidden;
}

.score-bar__inner {
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #2f7fc1, #48b08a);
  transition: width 0.4s ease;
}

.cta {
  margin: 0;
  color: #1f5f99;
  font-size: 13px;
  font-weight: 600;
}

.loading-box {
  padding: 60px;
  text-align: center;
  color: #6b7d92;
}
</style>
