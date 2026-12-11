<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ElDatePicker,
  ElDescriptions,
  ElDescriptionsItem,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElPagination,
  ElProgress,
  ElTable,
  ElTableColumn,
  ElTabPane,
  ElTabs,
  ElTag,
  ElTimeline,
  ElTimelineItem
} from 'element-plus'

import { internshipApi } from '@/api/internship'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  APPROVAL_ACTION_LABELS,
  EVALUATION_TYPE_LABELS,
  INTERNSHIP_STATUS_OPTIONS,
  WORKFLOW_STATUS_LABELS,
  type InternshipDetail,
  type InternshipLogItem
} from '@/types/internship'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const vLoading = ElLoading.directive

const internshipId = computed(() => Number(route.params.id))
const loading = ref(false)
const detail = ref<InternshipDetail | null>(null)

const canApprove = computed(() => authStore.hasPermission('api.internship.approve'))
const canReturn = computed(() => authStore.hasPermission('api.internship.return'))
const canReject = computed(() => authStore.hasPermission('api.internship.reject'))
const canLogCreate = computed(() => authStore.hasPermission('api.internship.log.create'))
const canLogReview = computed(() => authStore.hasPermission('api.internship.log.review'))
const canComplete = computed(() => authStore.hasPermission('api.internship.complete'))
const canEvaluate = computed(() => authStore.hasPermission('api.internship.evaluation.create'))

const approveDialog = ref(false)
const approveMode = ref<'approve' | 'return' | 'reject'>('approve')
const approveComment = ref('')
const approveSubmitting = ref(false)

const logs = ref<InternshipLogItem[]>([])
const logTotal = ref(0)
const logPage = ref(1)
const logSize = ref(5)
const logLoading = ref(false)

const logDialog = ref(false)
const logSaving = ref(false)
const logForm = reactive({ logDate: '', content: '' })

const reviewDialog = ref(false)
const reviewSaving = ref(false)
const reviewTarget = ref<InternshipLogItem | null>(null)
const reviewComment = ref('')

const approveTitle = computed(() => {
  if (approveMode.value === 'approve') return '审批通过'
  if (approveMode.value === 'return') return '退回修改'
  return '驳回申请'
})

const needComment = computed(() => approveMode.value !== 'approve')

async function loadDetail() {
  loading.value = true
  try {
    detail.value = await internshipApi.detail(internshipId.value)
  } catch {
    detail.value = null
  } finally {
    loading.value = false
  }
}

async function loadLogs() {
  logLoading.value = true
  try {
    const result = await internshipApi.pageLogs(internshipId.value, {
      page: logPage.value,
      size: logSize.value
    })
    logs.value = result.records
    logTotal.value = result.total
  } catch {
    logs.value = []
    logTotal.value = 0
  } finally {
    logLoading.value = false
  }
}

function handleLogPage(currentPage: number, pageSize: number) {
  logPage.value = currentPage
  logSize.value = pageSize
  void loadLogs()
}

function openApprove(target: 'approve' | 'return' | 'reject') {
  approveMode.value = target
  approveComment.value = ''
  approveDialog.value = true
}

async function submitApprove() {
  if (needComment.value && !approveComment.value.trim()) {
    ElMessage.warning('请填写审批意见')
    return
  }
  approveSubmitting.value = true
  try {
    if (approveMode.value === 'approve') {
      await internshipApi.approve(internshipId.value, approveComment.value.trim() || undefined)
      ElMessage.success('审批已通过')
    } else if (approveMode.value === 'return') {
      await internshipApi.returnBack(internshipId.value, approveComment.value.trim())
      ElMessage.success('已退回学生修改')
    } else {
      await internshipApi.reject(internshipId.value, approveComment.value.trim())
      ElMessage.success('申请已驳回')
    }
    approveDialog.value = false
    await loadDetail()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    approveSubmitting.value = false
  }
}

async function completeInternship() {
  try {
    await ElMessageBox.confirm(
      '确认结束本次实习吗？结束后学生可继续补充日志与评价。',
      '结束实习',
      { type: 'info', confirmButtonText: '确认结束', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await internshipApi.complete(internshipId.value)
    ElMessage.success('实习已结束')
    await loadDetail()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

function openLogDialog() {
  logForm.logDate = new Date().toISOString().slice(0, 10)
  logForm.content = ''
  logDialog.value = true
}

async function submitLog() {
  if (!logForm.logDate) {
    ElMessage.warning('请选择日志日期')
    return
  }
  if (!logForm.content.trim()) {
    ElMessage.warning('请填写日志内容')
    return
  }
  logSaving.value = true
  try {
    await internshipApi.addLog(internshipId.value, {
      logDate: logForm.logDate,
      content: logForm.content.trim()
    })
    ElMessage.success('实习日志已提交')
    logDialog.value = false
    logPage.value = 1
    await Promise.all([loadLogs(), loadDetail()])
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    logSaving.value = false
  }
}

function openReview(log: InternshipLogItem) {
  reviewTarget.value = log
  reviewComment.value = log.reviewComment ?? ''
  reviewDialog.value = true
}

async function submitReview() {
  if (!reviewTarget.value) {
    return
  }
  if (!reviewComment.value.trim()) {
    ElMessage.warning('请填写批阅意见')
    return
  }
  reviewSaving.value = true
  try {
    await internshipApi.reviewLog(reviewTarget.value.id, reviewComment.value.trim())
    ElMessage.success('批阅已保存')
    reviewDialog.value = false
    await loadLogs()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    reviewSaving.value = false
  }
}

function goEvaluation() {
  void router.push({ name: 'internship-evaluation' })
}

function goBack() {
  router.back()
}

onMounted(async () => {
  await loadDetail()
  if (detail.value) {
    void loadLogs()
  }
})
</script>

<template>
  <div class="page-shell" v-loading="loading">
    <AppPageHeader
      title="实习申请详情"
      description="查看审批进度、实习日志与三方评价。"
      show-back
      @back="goBack"
    >
      <template #actions>
        <AppButton
          v-if="detail?.actions.canComplete && canComplete"
          type="success"
          plain
          @click="completeInternship"
        >
          结束实习
        </AppButton>
        <AppButton
          v-if="detail?.actions.canAddLog && canLogCreate"
          type="primary"
          @click="openLogDialog"
        >
          提交日志
        </AppButton>
        <AppButton
          v-if="detail?.actions.canEvaluate && canEvaluate"
          type="primary"
          plain
          @click="goEvaluation"
        >
          去评价
        </AppButton>
      </template>
    </AppPageHeader>

    <el-empty v-if="!loading && !detail" description="实习申请不存在或无权限查看" />

    <template v-if="detail">
      <section class="card">
        <div class="card__head">
          <div>
            <h2>{{ detail.companyName }} · {{ detail.positionName }}</h2>
            <p class="card__sub">
              {{ detail.studentName || '—' }}（{{ detail.studentNo || '未绑定学号' }}）
              {{ detail.collegeName ? '· ' + detail.collegeName : '' }}
              {{ detail.className ? '· ' + detail.className : '' }}
            </p>
          </div>
          <div class="card__status">
            <AppStatusTag :status="detail.status" :options="INTERNSHIP_STATUS_OPTIONS" />
            <el-tag v-if="detail.currentNode" type="warning" effect="plain">
              当前节点：{{ detail.currentNode.nodeName }}
            </el-tag>
          </div>
        </div>

        <el-descriptions :column="2" border>
          <el-descriptions-item label="实习周期">
            {{ detail.startDate || '未填' }} 至 {{ detail.endDate || '未填' }}
          </el-descriptions-item>
          <el-descriptions-item label="企业导师">
            {{ detail.mentorName || '未指定（任意 HR 可审）' }}
          </el-descriptions-item>
          <el-descriptions-item label="辅导员">
            {{ detail.counselorName || '未匹配' }}
          </el-descriptions-item>
          <el-descriptions-item label="流程状态">
            {{ detail.workflowStatus ? WORKFLOW_STATUS_LABELS[detail.workflowStatus] || detail.workflowStatus : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="实习说明" :span="2">
            {{ detail.description || '未填写' }}
          </el-descriptions-item>
        </el-descriptions>

        <div
          v-if="detail.actions.canApprove && (canApprove || canReturn || canReject)"
          class="approve-bar"
        >
          <AppButton v-if="canApprove" type="success" @click="openApprove('approve')">审批通过</AppButton>
          <AppButton v-if="canReturn" type="warning" plain @click="openApprove('return')">退回修改</AppButton>
          <AppButton v-if="canReject" type="danger" plain @click="openApprove('reject')">驳回</AppButton>
        </div>
      </section>

      <el-tabs class="detail-tabs">
        <el-tab-pane label="审批进度">
          <section class="card">
            <el-timeline v-if="detail.timeline.length">
              <el-timeline-item
                v-for="(item, index) in detail.timeline"
                :key="index"
                :timestamp="item.createdAt || ''"
                placement="top"
                :type="item.action === 'REJECT' || item.action === 'RETURN' ? 'danger' : 'primary'"
              >
                <div class="timeline__title">
                  {{ item.nodeName || item.nodeCode }}
                  <el-tag size="small" effect="plain">
                    {{ item.action ? APPROVAL_ACTION_LABELS[item.action] : '操作' }}
                  </el-tag>
                </div>
                <p class="timeline__meta">操作人：{{ item.approverName || '—' }}</p>
                <p v-if="item.comment" class="timeline__comment">意见：{{ item.comment }}</p>
              </el-timeline-item>
            </el-timeline>
            <el-empty v-else description="暂无审批记录" />
          </section>
        </el-tab-pane>

        <el-tab-pane :label="`实习日志（${detail.logCount}）`">
          <section class="card">
            <el-table v-loading="logLoading" :data="logs" stripe border>
              <el-table-column prop="logDate" label="日期" width="120" />
              <el-table-column prop="content" label="日志内容" min-width="260" show-overflow-tooltip />
              <el-table-column prop="reviewComment" label="批阅意见" min-width="180" show-overflow-tooltip>
                <template #default="{ row }">
                  {{ row.reviewComment || '待批阅' }}
                </template>
              </el-table-column>
              <el-table-column prop="reviewerName" label="批阅人" width="110" />
              <el-table-column v-if="canLogReview" label="操作" width="90" align="center" fixed="right">
                <template #default="{ row }">
                  <AppButton text type="primary" @click="openReview(row)">批阅</AppButton>
                </template>
              </el-table-column>
            </el-table>
            <div class="list-pagination">
              <el-pagination
                v-model:current-page="logPage"
                v-model:page-size="logSize"
                background
                layout="total, prev, pager, next"
                :total="logTotal"
                :page-sizes="[5, 10, 20]"
                @current-change="handleLogPage"
              />
            </div>
          </section>
        </el-tab-pane>

        <el-tab-pane label="三方评价">
          <section class="card">
            <template v-if="detail.evaluation && detail.evaluation.evaluatedCount">
              <div class="summary">
                <div class="summary__score">
                  <span
                    class="summary__value"
                    :class="{ 'summary__value--pending': detail.evaluation.weightedScore === null }"
                  >
                    {{ detail.evaluation.weightedScore ?? '待汇总' }}
                  </span>
                  <span class="summary__label">加权总分（百分制）</span>
                </div>
                <div class="summary__progress">
                  <el-progress
                    v-if="detail.evaluation.weightedScore !== null"
                    :percentage="Number(detail.evaluation.weightedScore)"
                    :stroke-width="14"
                    :status="detail.evaluation.completed ? 'success' : undefined"
                  />
                  <p v-else class="summary__hint">三方评价收齐后自动计算加权总分</p>
                  <p class="summary__tip">
                    权重：企业
                    {{ Math.round((detail.evaluation.weights.company ?? 0) * 100) }}% · 校方
                    {{ Math.round((detail.evaluation.weights.school ?? 0) * 100) }}% · 学生
                    {{ Math.round((detail.evaluation.weights.student ?? 0) * 100) }}%
                    <span v-if="!detail.evaluation.completed">
                      ；已收 {{ detail.evaluation.evaluatedCount }}/3 份评价
                    </span>
                  </p>
                </div>
              </div>
              <el-table :data="detail.evaluation.evaluations" stripe border>
                <el-table-column label="评价方" width="180">
                  <template #default="{ row }">
                    {{ row.evaluatorType ? EVALUATION_TYPE_LABELS[row.evaluatorType] : '—' }}
                  </template>
                </el-table-column>
                <el-table-column prop="evaluatorName" label="评价人" width="130" />
                <el-table-column prop="score" label="评分" width="90" />
                <el-table-column prop="comment" label="评语" min-width="240" show-overflow-tooltip />
                <el-table-column prop="createdAt" label="提交时间" width="170" />
              </el-table>
            </template>
            <el-empty v-else description="暂无评价，审批通过后可提交" />
          </section>
        </el-tab-pane>
      </el-tabs>
    </template>

    <AppDialog
      v-model="approveDialog"
      :title="approveTitle"
      width="540px"
      :confirm-loading="approveSubmitting"
      @confirm="submitApprove"
    >
      <el-form label-width="90px">
        <el-form-item :label="needComment ? '审批意见' : '意见（选填）'" :required="needComment">
          <el-input
            v-model="approveComment"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="审批意见会记录在审批进度中"
          />
        </el-form-item>
      </el-form>
    </AppDialog>

    <AppDialog
      v-model="logDialog"
      title="提交实习日志"
      width="560px"
      :confirm-loading="logSaving"
      @confirm="submitLog"
    >
      <el-form label-width="90px">
        <el-form-item label="日志日期" required>
          <el-date-picker
            v-model="logForm.logDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="日志内容" required>
          <el-input
            v-model="logForm.content"
            type="textarea"
            :rows="5"
            maxlength="1000"
            show-word-limit
            placeholder="今天做了什么、学到什么、遇到的问题"
          />
        </el-form-item>
      </el-form>
    </AppDialog>

    <AppDialog
      v-model="reviewDialog"
      title="批阅实习日志"
      width="540px"
      :confirm-loading="reviewSaving"
      @confirm="submitReview"
    >
      <p class="dialog-target">{{ reviewTarget?.logDate }} · {{ reviewTarget?.content }}</p>
      <el-form label-width="90px">
        <el-form-item label="批阅意见" required>
          <el-input
            v-model="reviewComment"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            placeholder="给予学生反馈与建议"
          />
        </el-form-item>
      </el-form>
    </AppDialog>
  </div>
</template>

<style scoped>
.card {
  padding: 18px 20px 20px;
  margin-bottom: 16px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.card__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.card__head h2 {
  margin: 0;
  color: #182230;
  font-size: 18px;
}

.card__sub {
  margin: 6px 0 0;
  color: var(--app-text-secondary);
  font-size: 13px;
}

.card__status {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.approve-bar {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

.detail-tabs {
  margin-top: 8px;
}

.timeline__title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
  color: #182230;
}

.timeline__meta {
  margin: 4px 0 0;
  color: var(--app-text-secondary);
  font-size: 13px;
}

.timeline__comment {
  margin: 4px 0 0;
  color: #344054;
  font-size: 13px;
}

.list-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

.summary {
  display: flex;
  align-items: flex-start;
  gap: 32px;
  margin-bottom: 18px;
}

.summary__score {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 132px;
}

.summary__value {
  color: #1d4ed8;
  font-size: 32px;
  font-weight: 700;
  line-height: 1.2;
}

.summary__value--pending {
  margin-top: 6px;
  color: var(--app-text-secondary);
  font-size: 16px;
  font-weight: 500;
}

.summary__label {
  margin-top: 6px;
  color: var(--app-text-secondary);
  font-size: 12px;
  white-space: nowrap;
}

.summary__progress {
  flex: 1;
  min-width: 0;
  padding-top: 6px;
}

.summary__hint {
  margin: 0;
  color: #344054;
  font-size: 13px;
}

.summary__tip {
  margin: 8px 0 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.dialog-target {
  margin: 0 0 12px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f5f8fc;
  color: #344054;
  font-size: 13px;
}
</style>
