<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElDescriptions,
  ElDescriptionsItem,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElProgress,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag
} from 'element-plus'

import { jobApi } from '@/api/job'
import { resumeApi } from '@/api/resume'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  JOB_STATUS_OPTIONS,
  type JobMatchResult,
  type JobPostItem
} from '@/types/job'
import type { ResumeListItem } from '@/types/resume'

const authStore = useAuthStore()
const canMatch = computed(() => authStore.hasPermission('api.job.match'))
const canApply = computed(() => authStore.hasPermission('api.job.apply'))
const hasJobActions = computed(() => canMatch.value || canApply.value)

const vLoading = ElLoading.directive

const loading = ref(false)
const jobs = ref<JobPostItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({
  keyword: '',
  city: '',
  jobType: ''
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<JobPostItem | null>(null)
const matchLoading = ref(false)
const matchResult = ref<JobMatchResult | null>(null)
const applying = ref(false)

const resumeLoading = ref(false)
const resumes = ref<ResumeListItem[]>([])
const selectedResumeId = ref<number | null>(null)
const usableResumes = computed(() => resumes.value.filter((item) => item.status === 'READY'))

async function loadResumes() {
  if (!hasJobActions.value) {
    return
  }
  resumeLoading.value = true
  try {
    const result = await resumeApi.pageResumes({ page: 1, size: 50 })
    resumes.value = result.records
    if (!usableResumes.value.some((item) => item.id === selectedResumeId.value)) {
      selectedResumeId.value = usableResumes.value.length ? usableResumes.value[0].id : null
    }
  } catch {
    resumes.value = []
    selectedResumeId.value = null
  } finally {
    resumeLoading.value = false
  }
}

function formatSalary(row: JobPostItem | null) {
  if (!row || (row.salaryMin === null && row.salaryMax === null)) {
    return '面议'
  }
  const min = row.salaryMin === null ? '-' : row.salaryMin
  const max = row.salaryMax === null ? '-' : row.salaryMax
  return `${min} - ${max} 元/月`
}

async function loadJobs() {
  loading.value = true
  try {
    const result = await jobApi.pageJobs({
      keyword: query.keyword || undefined,
      city: query.city || undefined,
      jobType: query.jobType || undefined,
      page: page.value,
      size: size.value
    })
    jobs.value = result.records
    total.value = result.total
  } catch {
    jobs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  void loadJobs()
}

function handleReset() {
  query.keyword = ''
  query.city = ''
  query.jobType = ''
  page.value = 1
  void loadJobs()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  void loadJobs()
}

async function openDetail(row: JobPostItem) {
  detailVisible.value = true
  detailLoading.value = true
  matchResult.value = null
  detail.value = null
  void loadResumes()
  try {
    detail.value = await jobApi.getJob(row.id)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

async function handleMatch() {
  if (!detail.value) {
    return
  }
  matchLoading.value = true
  try {
    matchResult.value = await jobApi.matchJob(detail.value.id, selectedResumeId.value)
    if (detail.value) {
      detail.value.matchScore = matchResult.value.matchScore
    }
    ElMessage.success('匹配计算完成')
  } catch {
    matchResult.value = null
  } finally {
    matchLoading.value = false
  }
}

async function handleApply() {
  if (!detail.value) {
    return
  }
  if (!selectedResumeId.value) {
    ElMessage.warning('请先选择简历；如暂无可用简历，请到“智能简历”上传并完成解析')
    return
  }
  try {
    await ElMessageBox.confirm(
      `确认使用所选简历申请「${detail.value.jobName}」吗？提交后可在“岗位申请”页面跟踪进度。`,
      '提交岗位申请',
      { type: 'warning', confirmButtonText: '确认申请', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  applying.value = true
  try {
    await jobApi.applyJob(detail.value.id, selectedResumeId.value)
    detail.value.applied = true
    ElMessage.success('申请提交成功')
    void loadJobs()
  } catch {
    // 错误信息已由请求拦截器统一提示
  } finally {
    applying.value = false
  }
}

onMounted(() => {
  void loadJobs()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="岗位广场"
      description="浏览企业发布的招聘岗位，查看岗位详情，并使用本地规则引擎进行岗位匹配参考。"
    >
      <template #actions>
        <AppButton :loading="loading" @click="loadJobs">刷新列表</AppButton>
      </template>
    </AppPageHeader>

    <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-form-item label="关键词">
        <el-input v-model="query.keyword" placeholder="岗位名称 / 任职要求" clearable />
      </el-form-item>
      <el-form-item label="城市">
        <el-input v-model="query.city" placeholder="如：杭州" clearable />
      </el-form-item>
      <el-form-item label="岗位类型">
        <el-select v-model="query.jobType" placeholder="全部类型" clearable style="width: 160px">
          <el-option label="实习" value="实习" />
          <el-option label="全职" value="全职" />
          <el-option label="兼职" value="兼职" />
        </el-select>
      </el-form-item>
    </AppSearch>

    <el-table v-loading="loading" :data="jobs" stripe border>
      <el-table-column prop="jobName" label="岗位名称" min-width="180" />
      <el-table-column prop="companyName" label="企业" min-width="140" />
      <el-table-column prop="city" label="城市" width="90" />
      <el-table-column label="薪资" width="150">
        <template #default="{ row }">{{ formatSalary(row) }}</template>
      </el-table-column>
      <el-table-column prop="educationRequirement" label="学历要求" width="100" />
      <el-table-column prop="deadline" label="截止时间" width="170" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <AppStatusTag :status="row.status" :options="JOB_STATUS_OPTIONS" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" align="center">
        <template #default="{ row }">
          <AppButton text type="primary" @click="openDetail(row)">查看详情</AppButton>
        </template>
      </el-table-column>
    </el-table>

    <div class="list-pagination">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        background
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50]"
        @current-change="handlePageChange"
        @size-change="handlePageChange"
      />
    </div>

    <AppDialog v-model="detailVisible" title="岗位详情" width="760px" :show-footer="false">
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="岗位名称">{{ detail.jobName }}</el-descriptions-item>
            <el-descriptions-item label="企业">{{ detail.companyName || '-' }}</el-descriptions-item>
            <el-descriptions-item label="岗位类型">{{ detail.jobType || '-' }}</el-descriptions-item>
            <el-descriptions-item label="工作城市">{{ detail.city || '-' }}</el-descriptions-item>
            <el-descriptions-item label="学历要求">{{ detail.educationRequirement || '-' }}</el-descriptions-item>
            <el-descriptions-item label="薪资范围">{{ formatSalary(detail) }}</el-descriptions-item>
            <el-descriptions-item label="截止时间">{{ detail.deadline || '不限' }}</el-descriptions-item>
            <el-descriptions-item label="岗位状态">
              <AppStatusTag :status="detail.status" :options="JOB_STATUS_OPTIONS" size="small" />
            </el-descriptions-item>
            <el-descriptions-item label="岗位描述" :span="2">
              {{ detail.jobDescription || '暂无描述' }}
            </el-descriptions-item>
            <el-descriptions-item label="任职要求" :span="2">
              {{ detail.requirements || '暂无要求' }}
            </el-descriptions-item>
          </el-descriptions>

          <div v-if="hasJobActions" class="detail-actions">
            <div class="resume-picker">
              <span class="resume-picker__label">匹配/投递简历</span>
              <el-select
                v-model="selectedResumeId"
                :loading="resumeLoading"
                placeholder="请选择简历"
                style="width: 260px"
              >
                <el-option
                  v-for="item in usableResumes"
                  :key="item.id"
                  :label="`${item.title}（v${item.latestVersionNo ?? 1}）`"
                  :value="item.id"
                />
              </el-select>
              <span v-if="!resumeLoading && !usableResumes.length" class="resume-picker__hint">
                暂无可用简历，请先到“智能简历”上传并完成解析
              </span>
            </div>
            <AppButton v-if="canMatch" type="primary" :loading="matchLoading" @click="handleMatch">计算匹配度</AppButton>
            <AppButton
              v-if="canApply"
              type="success"
              :loading="applying"
              :disabled="detail.applied || detail.status !== 'PUBLISHED' || !selectedResumeId"
              @click="handleApply"
            >
              {{ detail.applied ? '已申请' : '一键申请' }}
            </AppButton>
            <el-tag v-if="detail.matchScore !== null" type="info" effect="light">
              最近匹配分数：{{ detail.matchScore }}
            </el-tag>
          </div>

          <div v-if="matchResult" class="match-panel">
            <div class="match-panel__score">
              <span>匹配分数</span>
              <el-progress
                type="dashboard"
                :percentage="Math.min(100, Number(matchResult.matchScore))"
                :width="120"
              />
            </div>
            <div class="match-panel__body">
              <p v-if="matchResult.resumeId">
                <strong>使用简历：</strong>{{ matchResult.resumeTitle || `简历 #${matchResult.resumeId}` }} · 第
                {{ matchResult.resumeVersionNo ?? 1 }} 版
              </p>
              <p><strong>技能：</strong>{{ matchResult.skillMatch }}</p>
              <p><strong>学历：</strong>{{ matchResult.educationMatch }}</p>
              <p><strong>意向：</strong>{{ matchResult.intentionMatch }}</p>
              <div class="match-panel__list">
                <strong>匹配理由</strong>
                <ul>
                  <li v-for="(reason, index) in matchResult.matchReasons" :key="index">{{ reason }}</li>
                </ul>
              </div>
              <div v-if="matchResult.improvementSuggestions.length" class="match-panel__list">
                <strong>改进建议</strong>
                <ul>
                  <li v-for="(suggestion, index) in matchResult.improvementSuggestions" :key="index">
                    {{ suggestion }}
                  </li>
                </ul>
              </div>
              <div class="match-panel__source">
                <el-tag :type="matchResult.sourceType === 'AI' ? 'success' : 'info'" effect="plain">
                  结果来源：{{ matchResult.sourceType === 'RULE' ? '本地规则' : matchResult.sourceType }}
                </el-tag>
                <span>{{ matchResult.disclaimer }}</span>
              </div>
            </div>
          </div>
        </template>
      </div>
    </AppDialog>
  </div>
</template>

<style scoped>
.list-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.detail-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 18px;
}

.resume-picker {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  width: 100%;
}

.resume-picker__label {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.resume-picker__hint {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.match-panel {
  display: grid;
  grid-template-columns: 150px minmax(0, 1fr);
  gap: 18px;
  margin-top: 18px;
  padding: 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fbfdff;
}

.match-panel__score {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  color: var(--app-text-secondary);
  font-size: 13px;
}

.match-panel__body p {
  margin: 0 0 8px;
  color: #344054;
  font-size: 14px;
  line-height: 1.7;
}

.match-panel__list {
  margin-top: 10px;
  color: #344054;
  font-size: 14px;
}

.match-panel__list ul {
  margin: 6px 0 0;
  padding-left: 18px;
  line-height: 1.8;
}

.match-panel__source {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

@media (max-width: 900px) {
  .match-panel {
    grid-template-columns: 1fr;
  }
}
</style>
