<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElLoading,
  ElMessage,
  ElOption,
  ElProgress,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag
} from 'element-plus'

import { internshipApi } from '@/api/internship'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import {
  EVALUATION_TYPE_LABELS,
  type EvaluationSummary,
  type EvaluationType,
  type InternshipListItem
} from '@/types/internship'

const authStore = useAuthStore()

const vLoading = ElLoading.directive

const canView = computed(() => authStore.hasPermission('page.internship.evaluation'))
const canSubmit = computed(() => authStore.hasPermission('api.internship.evaluation.create'))

const appsLoading = ref(false)
const apps = ref<InternshipListItem[]>([])
const selectedId = ref<number | null>(null)
const summary = ref<EvaluationSummary | null>(null)
const loading = ref(false)
const submitting = ref(false)
const form = reactive({ score: 85, comment: '' })

const selectedApp = computed(() => apps.value.find((item) => item.id === selectedId.value) ?? null)

const myEvaluationType = computed<EvaluationType | null>(() => {
  if (authStore.hasRole('STUDENT')) {
    return 'STUDENT'
  }
  if (authStore.hasRole('HR')) {
    return 'COMPANY'
  }
  if (authStore.hasRole('COUNSELOR') || authStore.hasRole('COLLEGE_ADMIN')) {
    return 'SCHOOL'
  }
  return null
})

const alreadyEvaluated = computed(() => {
  if (!summary.value || !myEvaluationType.value) {
    return false
  }
  return summary.value.evaluations.some((item) => item.evaluatorType === myEvaluationType.value)
})

const weightText = computed(() => {
  if (!summary.value) {
    return ''
  }
  const weights = summary.value.weights
  return `企业 ${Math.round((weights.company ?? 0) * 100)}% · 校方 ${Math.round(
    (weights.school ?? 0) * 100
  )}% · 学生 ${Math.round((weights.student ?? 0) * 100)}%`
})

async function loadApps() {
  appsLoading.value = true
  try {
    const result = await internshipApi.page({ onlyMine: true, page: 1, size: 50 })
    apps.value = result.records.filter(
      (item) => item.status === 'PASSED' || item.status === 'COMPLETED'
    )
    if (!selectedId.value && apps.value.length) {
      selectedId.value = apps.value[0].id
    }
  } catch {
    apps.value = []
  } finally {
    appsLoading.value = false
  }
}

async function loadSummary() {
  if (!selectedId.value) {
    summary.value = null
    return
  }
  loading.value = true
  try {
    summary.value = await internshipApi.summary(selectedId.value)
  } catch {
    summary.value = null
  } finally {
    loading.value = false
  }
}

async function handleAppChange() {
  form.score = 85
  form.comment = ''
  await loadSummary()
}

async function submitEvaluation() {
  if (!selectedId.value) {
    return
  }
  if (form.score === null || form.score < 0 || form.score > 100) {
    ElMessage.warning('评分需在 0-100 之间')
    return
  }
  submitting.value = true
  try {
    summary.value = await internshipApi.submitEvaluation(selectedId.value, {
      score: form.score,
      comment: form.comment.trim() || null
    })
    ElMessage.success('评价已提交')
    form.comment = ''
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  if (!canView.value) {
    return
  }
  await loadApps()
  await loadSummary()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="三方评价"
      description="企业导师、校方（辅导员/院系管理员）与学生三方评分，按 50% / 30% / 20% 加权生成百分制总分。"
    />

    <el-alert
      v-if="!canView"
      title="当前账号没有三方评价页面权限。"
      type="warning"
      :closable="false"
      show-icon
      class="role-alert"
    />

    <template v-if="canView">
      <section class="toolbar">
        <span class="toolbar__label">选择实习</span>
        <el-select
          v-model="selectedId"
          :loading="appsLoading"
          placeholder="请选择审批通过的实习"
          style="width: 420px"
          @change="handleAppChange"
        >
          <el-option
            v-for="item in apps"
            :key="item.id"
            :label="`${item.companyName} · ${item.positionName}`"
            :value="item.id"
          />
        </el-select>
        <el-tag v-if="selectedApp" size="small" effect="plain">
          {{ selectedApp.status === 'COMPLETED' ? '已结束' : '进行中' }}
        </el-tag>
      </section>

      <el-empty
        v-if="!appsLoading && !apps.length"
        description="暂无审批通过的实习；审批通过后才能提交评价"
      />

      <template v-if="selectedId && summary">
        <section v-loading="loading" class="card">
          <div class="summary">
            <div class="summary__score">
              <span
                class="summary__value"
                :class="{ 'summary__value--pending': summary.weightedScore === null }"
              >
                {{ summary.weightedScore ?? '待汇总' }}
              </span>
              <span class="summary__label">加权总分（百分制）</span>
            </div>
            <div class="summary__progress">
              <el-progress
                v-if="summary.weightedScore !== null"
                :percentage="Number(summary.weightedScore)"
                :stroke-width="14"
                :status="summary.completed ? 'success' : undefined"
              />
              <p v-else class="summary__hint">三方评价收齐后自动计算加权总分</p>
              <p class="summary__tip">
                权重：{{ weightText }}
                <span v-if="!summary.completed">
                  ；已收 {{ summary.evaluatedCount }}/3 份评价
                </span>
              </p>
            </div>
          </div>

          <el-table :data="summary.evaluations" stripe border>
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
        </section>

        <section v-if="canSubmit" class="card">
          <h3 class="card__title">提交我的评价</h3>
          <p class="card__tip">
            每个账号对同一实习只能提交一次评价；学生提交为学生自评，企业 HR 提交为企业评价，辅导员/院系管理员提交为校方评价。
          </p>
          <el-alert
            v-if="alreadyEvaluated"
            type="success"
            :closable="false"
            show-icon
            title="你已提交过该实习的评价"
            description="同一账号对同一实习只能提交一次评价，已提交内容不可修改。"
          />
          <el-form v-else label-width="90px">
            <el-form-item label="评分" required>
              <el-input-number v-model="form.score" :min="0" :max="100" :step="1" />
              <span class="score-unit">分（0-100）</span>
            </el-form-item>
            <el-form-item label="评语">
              <el-input
                v-model="form.comment"
                type="textarea"
                :rows="4"
                maxlength="500"
                show-word-limit
                placeholder="实习表现、能力提升与建议"
              />
            </el-form-item>
            <el-form-item>
              <AppButton type="primary" :loading="submitting" @click="submitEvaluation">
                提交评价
              </AppButton>
            </el-form-item>
          </el-form>
        </section>
      </template>
    </template>
  </div>
</template>

<style scoped>
.role-alert {
  margin-bottom: 16px;
}

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
  margin-bottom: 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.toolbar__label {
  color: #344054;
  font-size: 14px;
}

.card {
  padding: 18px 20px 20px;
  margin-bottom: 16px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.card__title {
  margin: 0 0 6px;
  color: #182230;
  font-size: 16px;
}

.card__tip {
  margin: 0 0 16px;
  color: var(--app-text-secondary);
  font-size: 12px;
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

.score-unit {
  margin-left: 10px;
  color: var(--app-text-secondary);
  font-size: 13px;
}
</style>
