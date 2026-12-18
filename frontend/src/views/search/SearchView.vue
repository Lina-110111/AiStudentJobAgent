<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  ElButton,
  ElCard,
  ElEmpty,
  ElInput,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElTag
} from 'element-plus'

import AppPageHeader from '@/components/common/AppPageHeader.vue'
import { searchApi } from '@/api/search'
import { useAuthStore } from '@/stores/auth'
import type {
  IndexStatusView,
  JobSearchHitView,
  JobSearchParams,
  PolicySearchHitView,
  PolicySearchParams
} from '@/types/search'

const authStore = useAuthStore()
const canRebuild = computed(() => authStore.hasPermission('api.search.index.rebuild'))
const vLoading = ElLoading.directive

const activeTab = ref<'jobs' | 'policies' | 'admin'>('jobs')
const PAGE_SIZE = 10

const JOB_TYPE_OPTIONS = ['实习', '全职', '兼职', '校招']

function formatDate(ts: number | null | undefined): string {
  if (!ts) return ''
  return new Date(ts).toLocaleDateString('zh-CN')
}

function formatDateTime(ts: number | null | undefined): string {
  if (!ts) return ''
  return new Date(ts).toLocaleString('zh-CN', { hour12: false })
}

function formatScore(score: number | null | undefined): string {
  if (score == null) return ''
  return score.toFixed(2)
}

function salaryRange(min: number | null, max: number | null): string {
  if (min == null && max == null) return '薪资面议'
  const lo = min ?? 0
  const hi = max ?? 0
  return `${lo} - ${hi}`
}

/** 取高亮片段（已带 <em> 标签，可直接 v-html），无命中时回退原文 */
function highlightOf(
  highlight: Record<string, string[]> | null,
  field: string,
  fallback: string
): string {
  const fragment = highlight?.[field]?.[0]
  return fragment || fallback
}

// ----------------------- 岗位检索 -----------------------
const jobKeyword = ref('')
const jobCity = ref('')
const jobType = ref('')
const jobs = ref<JobSearchHitView[]>([])
const jobTotal = ref(0)
const jobLastSort = ref('')
const jobHasMore = ref(false)
const jobLoading = ref(false)

async function searchJobs(reset: boolean) {
  jobLoading.value = true
  try {
    const params: JobSearchParams = {
      keyword: jobKeyword.value.trim() || undefined,
      city: jobCity.value.trim() || undefined,
      jobType: jobType.value || undefined,
      size: PAGE_SIZE
    }
    if (!reset && jobLastSort.value) {
      params.searchAfter = jobLastSort.value
    }
    const res = await searchApi.searchJobs(params)
    if (reset) jobs.value = []
    jobs.value.push(...res.records)
    jobTotal.value = res.total
    jobLastSort.value = res.lastSort ? JSON.stringify(res.lastSort) : ''
    jobHasMore.value = !!res.lastSort
  } finally {
    jobLoading.value = false
  }
}

function resetJobs() {
  jobLastSort.value = ''
  return searchJobs(true)
}

// ----------------------- 政策检索 -----------------------
const policyKeyword = ref('')
const policyCategoryId = ref<number | undefined>(undefined)
const policies = ref<PolicySearchHitView[]>([])
const policyTotal = ref(0)
const policyLastSort = ref('')
const policyHasMore = ref(false)
const policyLoading = ref(false)

async function searchPolicies(reset: boolean) {
  policyLoading.value = true
  try {
    const params: PolicySearchParams = {
      keyword: policyKeyword.value.trim() || undefined,
      categoryId: policyCategoryId.value,
      size: PAGE_SIZE
    }
    if (!reset && policyLastSort.value) {
      params.searchAfter = policyLastSort.value
    }
    const res = await searchApi.searchPolicies(params)
    if (reset) policies.value = []
    policies.value.push(...res.records)
    policyTotal.value = res.total
    policyLastSort.value = res.lastSort ? JSON.stringify(res.lastSort) : ''
    policyHasMore.value = !!res.lastSort
  } finally {
    policyLoading.value = false
  }
}

function resetPolicies() {
  policyLastSort.value = ''
  return searchPolicies(true)
}

// ----------------------- 索引管理（仅管理员） -----------------------
const indexList = ref<IndexStatusView[]>([])
const indexLoading = ref(false)

async function loadIndexStatus() {
  indexLoading.value = true
  try {
    indexList.value = await searchApi.indexStatus()
  } finally {
    indexLoading.value = false
  }
}

async function rebuild(index: 'jobs' | 'policies') {
  const label = index === 'jobs' ? '岗位' : '政策'
  try {
    await ElMessageBox.confirm(
      `确认重建${label}索引？将清空并从数据库全量重建，期间检索可能短暂为空。`,
      '索引重建',
      { type: 'warning', confirmButtonText: '确认重建', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    const view =
      index === 'jobs' ? await searchApi.rebuildJobs() : await searchApi.rebuildPolicies()
    ElMessage.success(`${label}索引重建完成，当前文档数：${view.documentCount}`)
    await loadIndexStatus()
  } catch {
    // http 拦截器已提示错误
  }
}

onMounted(() => {
  searchJobs(true)
  if (canRebuild.value) loadIndexStatus()
})
</script>

<template>
  <div class="search-page">
    <AppPageHeader
      title="全文检索"
      description="基于 Elasticsearch + IK 中文分词的岗位 / 政策全文检索，支持相关性排序、高亮与深分页（search_after）。"
    />

    <el-tabs v-model="activeTab" class="search-tabs">
      <!-- 岗位检索 -->
      <el-tab-pane label="岗位检索" name="jobs">
        <div class="search-bar" v-loading="jobLoading">
          <el-input
            v-model="jobKeyword"
            placeholder="输入关键词，如：Java 后端、数据分析"
            clearable
            class="search-bar__keyword"
            @keyup.enter="resetJobs"
          />
          <el-input
            v-model="jobCity"
            placeholder="城市（如：北京）"
            clearable
            class="search-bar__field"
            @keyup.enter="resetJobs"
          />
          <el-select v-model="jobType" placeholder="岗位类型" clearable class="search-bar__field">
            <el-option v-for="t in JOB_TYPE_OPTIONS" :key="t" :label="t" :value="t" />
          </el-select>
          <el-button type="primary" @click="resetJobs">搜索</el-button>
        </div>

        <p class="result-summary">共命中 {{ jobTotal }} 条，已加载 {{ jobs.length }} 条</p>

        <div v-if="jobs.length === 0 && !jobLoading" class="result-empty">
          <el-empty description="暂无命中，试试其它关键词" />
        </div>

        <div class="result-list">
          <el-card v-for="job in jobs" :key="job.id" shadow="hover" class="result-card">
            <div class="result-card__title">
              <span class="result-card__name" v-html="highlightOf(job.highlight, 'jobName', job.jobName)" />
              <el-tag v-if="job.score != null" type="info" size="small" effect="plain">
                相关度 {{ formatScore(job.score) }}
              </el-tag>
            </div>
            <div class="result-card__meta">
              <el-tag size="small">{{ job.jobType || '—' }}</el-tag>
              <span>{{ job.city || '城市不限' }}</span>
              <span>{{ job.educationRequirement || '学历不限' }}</span>
              <span class="result-card__salary">{{ salaryRange(job.salaryMin, job.salaryMax) }}</span>
            </div>
            <div class="result-card__company">
              {{ job.companyName || '未知企业' }}
              <span v-if="job.deadline" class="result-card__deadline">
                截止：{{ formatDate(job.deadline) }}
              </span>
            </div>
            <div v-if="job.highlight?.requirements?.length" class="result-card__snippet">
              <span class="result-card__snippet-label">要求：</span>
              <span v-html="job.highlight.requirements[0]" />
            </div>
          </el-card>
        </div>

        <div class="load-more">
          <el-button v-if="jobHasMore" :loading="jobLoading" @click="searchJobs(false)">
            加载更多
          </el-button>
          <span v-else-if="jobs.length > 0" class="load-more__end">— 已到最后一页 —</span>
        </div>
      </el-tab-pane>

      <!-- 政策检索 -->
      <el-tab-pane label="政策检索" name="policies">
        <div class="search-bar" v-loading="policyLoading">
          <el-input
            v-model="policyKeyword"
            placeholder="输入关键词，如：就业补贴、创业扶持"
            clearable
            class="search-bar__keyword"
            @keyup.enter="resetPolicies"
          />
          <el-input
            v-model.number="policyCategoryId"
            placeholder="分类 ID（可选）"
            clearable
            class="search-bar__field"
            type="number"
            @keyup.enter="resetPolicies"
          />
          <el-button type="primary" @click="resetPolicies">搜索</el-button>
        </div>

        <p class="result-summary">共命中 {{ policyTotal }} 条，已加载 {{ policies.length }} 条</p>

        <div v-if="policies.length === 0 && !policyLoading" class="result-empty">
          <el-empty description="暂无命中，试试其它关键词" />
        </div>

        <div class="result-list">
          <el-card v-for="p in policies" :key="p.id" shadow="hover" class="result-card">
            <div class="result-card__title">
              <span class="result-card__name" v-html="highlightOf(p.highlight, 'title', p.title)" />
              <el-tag v-if="p.score != null" type="info" size="small" effect="plain">
                相关度 {{ formatScore(p.score) }}
              </el-tag>
            </div>
            <div class="result-card__meta">
              <span>{{ p.issuingDepartment || '—' }}</span>
              <span v-if="p.publishDate">发布：{{ formatDate(p.publishDate) }}</span>
              <span v-if="p.categoryId != null">分类：{{ p.categoryId }}</span>
            </div>
            <div v-if="p.highlight?.content?.length" class="result-card__snippet">
              <span v-html="p.highlight.content[0]" />
            </div>
            <div v-else-if="p.highlight?.title?.length" class="result-card__snippet">
              <span v-html="p.highlight.title[0]" />
            </div>
          </el-card>
        </div>

        <div class="load-more">
          <el-button v-if="policyHasMore" :loading="policyLoading" @click="searchPolicies(false)">
            加载更多
          </el-button>
          <span v-else-if="policies.length > 0" class="load-more__end">— 已到最后一页 —</span>
        </div>
      </el-tab-pane>

      <!-- 索引管理（仅 COLLEGE_ADMIN 可见） -->
      <el-tab-pane v-if="canRebuild" label="索引管理" name="admin">
        <div class="admin-bar">
          <el-button @click="loadIndexStatus">刷新状态</el-button>
          <el-button type="warning" @click="rebuild('jobs')">重建岗位索引</el-button>
          <el-button type="warning" @click="rebuild('policies')">重建政策索引</el-button>
        </div>
        <el-table v-loading="indexLoading" :data="indexList" border stripe>
          <el-table-column prop="index" label="索引名" min-width="140" />
          <el-table-column label="是否存在" width="120">
            <template #default="{ row }">
              <el-tag :type="row.exists ? 'success' : 'danger'">
                {{ row.exists ? '存在' : '缺失' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="documentCount" label="文档数" width="140" />
          <el-table-column label="最近刷新" min-width="180">
            <template #default>
              {{ formatDateTime(Date.now()) }}
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.search-page {
  padding: 4px 0 24px;
}

.search-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 12px;
}

.search-bar__keyword {
  flex: 1 1 320px;
  max-width: 480px;
}

.search-bar__field {
  width: 160px;
}

.result-summary {
  margin: 4px 0 12px;
  color: var(--app-text-secondary, #6b7280);
  font-size: 13px;
}

.result-empty {
  padding: 32px 0;
}

.result-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 14px;
}

.result-card {
  border-radius: 8px;
}

.result-card__title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.result-card__name {
  font-size: 16px;
  font-weight: 600;
  color: #182230;
}

.result-card__name :deep(em) {
  color: #f56c6c;
  font-style: normal;
  background: #fef0f0;
  padding: 0 2px;
  border-radius: 2px;
}

.result-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 8px;
  color: #4b5563;
  font-size: 13px;
}

.result-card__salary {
  color: #e6a23c;
  font-weight: 600;
}

.result-card__company {
  margin-top: 8px;
  color: #6b7280;
  font-size: 13px;
}

.result-card__deadline {
  margin-left: 10px;
  color: #909399;
}

.result-card__snippet {
  margin-top: 8px;
  color: #4b5563;
  font-size: 13px;
  line-height: 1.7;
}

.result-card__snippet-label {
  color: #909399;
}

.result-card__snippet :deep(em) {
  color: #f56c6c;
  font-style: normal;
  background: #fef0f0;
  padding: 0 2px;
  border-radius: 2px;
}

.load-more {
  display: flex;
  justify-content: center;
  margin-top: 18px;
}

.load-more__end {
  color: #c0c4cc;
  font-size: 13px;
}

.admin-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
}
</style>
