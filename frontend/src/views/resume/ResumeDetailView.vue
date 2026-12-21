<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ElAlert,
  ElCollapse,
  ElCollapseItem,
  ElDescriptions,
  ElDescriptionsItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElProgress,
  ElTable,
  ElTableColumn,
  ElTag,
  ElTimeline,
  ElTimelineItem
} from 'element-plus'

import { openResumeFile, resumeApi } from '@/api/resume'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  DIAGNOSIS_SOURCE_LABELS,
  RESUME_PARSE_STATUS_OPTIONS,
  RESUME_STATUS_OPTIONS,
  type ResumeContent,
  type ResumeDetail,
  type ResumeDiagnosis,
  type ResumeTemplate,
  type ResumeVersionItem
} from '@/types/resume'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const vLoading = ElLoading.directive

const resumeId = computed(() => Number(route.params.id))
/** 详情页必须带合法简历 id；菜单或手输路径进来时是占位串，不能拿去请求接口。 */
const idValid = computed(() => Number.isInteger(resumeId.value) && resumeId.value > 0)
const isStudent = computed(() => authStore.hasRole('STUDENT'))
const canDiagnose = computed(() => authStore.hasPermission('button.resume.diagnose'))
const canParse = computed(() => authStore.hasPermission('button.resume.parse'))

const loading = ref(false)
const detail = ref<ResumeDetail | null>(null)
const templates = ref<ResumeTemplate[]>([])
const versions = ref<ResumeVersionItem[]>([])
const targetPosition = ref('')
const diagnosing = ref(false)
const parsing = ref(false)
const previewing = ref(false)

const versionVisible = ref(false)
const versionLoading = ref(false)
const versionContent = ref<ResumeContent | null>(null)
const versionNo = ref<number | null>(null)

const content = computed<ResumeContent | null>(() => detail.value?.content ?? null)
const diagnosis = computed<ResumeDiagnosis | null>(() => detail.value?.latestDiagnosis ?? null)
const templateName = computed(() => {
  const code = detail.value?.templateCode
  return templates.value.find((item) => item.code === code)?.name ?? code ?? '-'
})

function formatTime(value: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 16)
}

function formatDateRange(start: string, end: string) {
  const left = start || ''
  const right = end || ''
  if (!left && !right) {
    return '时间未填写'
  }
  return `${left} - ${right}`.trim()
}

async function loadAll() {
  if (!idValid.value) {
    detail.value = null
    return
  }
  loading.value = true
  try {
    detail.value = await resumeApi.getResume(resumeId.value)
    targetPosition.value = detail.value.content?.basic?.jobIntention ?? ''
  } catch {
    detail.value = null
    loading.value = false
    return
  }
  // 模板与版本属于辅助信息：辅导员等只读角色可能没有模板权限，失败时降级展示，不影响主内容
  try {
    templates.value = await resumeApi.listTemplates()
  } catch {
    templates.value = []
  }
  try {
    versions.value = await resumeApi.listVersions(resumeId.value)
  } catch {
    versions.value = []
  }
  loading.value = false
}

async function handleDiagnose() {
  diagnosing.value = true
  try {
    const report = await resumeApi.diagnoseResume(resumeId.value, targetPosition.value.trim() || undefined)
    if (detail.value) {
      detail.value.latestDiagnosis = report
    }
    ElMessage.success(
      report.sourceType === 'AI' ? 'AI 诊断完成' : '诊断完成（本地规则结果，未调用大模型）'
    )
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    diagnosing.value = false
  }
}

async function handleParse() {
  parsing.value = true
  try {
    detail.value = await resumeApi.parseResume(resumeId.value)
    versions.value = await resumeApi.listVersions(resumeId.value)
    ElMessage.success('简历已重新解析')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    parsing.value = false
  }
}

async function handlePreview() {
  previewing.value = true
  try {
    await openResumeFile(resumeId.value)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '简历原文件打开失败')
  } finally {
    previewing.value = false
  }
}

async function openVersion(item: ResumeVersionItem) {
  versionVisible.value = true
  versionLoading.value = true
  versionContent.value = null
  versionNo.value = item.versionNo
  try {
    versionContent.value = await resumeApi.getVersionContent(resumeId.value, item.versionNo)
  } catch {
    versionVisible.value = false
  } finally {
    versionLoading.value = false
  }
}

function goEdit() {
  void router.push(`/resumes/${resumeId.value}/edit`)
}

function goBack() {
  void router.push('/resumes')
}

onMounted(() => {
  void loadAll()
})
</script>

<template>
  <div v-loading="loading" class="page-shell">
    <AppPageHeader
      :title="detail?.title || '简历详情'"
      description="查看结构化解析结果、AI 诊断报告与历史版本。"
      show-back
      @back="goBack"
    >
      <template #actions>
        <AppButton :loading="previewing" @click="handlePreview">预览原文件</AppButton>
        <AppButton v-if="canParse && isStudent" :loading="parsing" @click="handleParse">重新解析</AppButton>
        <AppButton v-if="detail?.canEdit" type="primary" @click="goEdit">在线编辑</AppButton>
      </template>
    </AppPageHeader>

    <template v-if="detail">
      <el-alert
        v-if="detail.parseStatus === 'FAILED'"
        type="error"
        show-icon
        :closable="false"
        title="最近一次解析失败"
        :description="detail.parseMessage || '请确认文件内容可复制文字后重新解析'"
        class="block-gap"
      />

      <section class="card">
        <el-descriptions :column="3" border>
          <el-descriptions-item label="所属学生">
            {{ detail.studentName || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="原文件">{{ detail.fileName }}</el-descriptions-item>
          <el-descriptions-item label="文件格式">{{ detail.fileType }}</el-descriptions-item>
          <el-descriptions-item label="简历状态">
            <AppStatusTag :status="detail.status" :options="RESUME_STATUS_OPTIONS" size="small" />
          </el-descriptions-item>
          <el-descriptions-item label="解析状态">
            <AppStatusTag
              v-if="detail.parseStatus"
              :status="detail.parseStatus"
              :options="RESUME_PARSE_STATUS_OPTIONS"
              size="small"
            />
            <span v-else>-</span>
          </el-descriptions-item>
          <el-descriptions-item label="当前模板">{{ templateName }}（v{{ detail.latestVersionNo ?? 1 }}）</el-descriptions-item>
          <el-descriptions-item label="解析时间">{{ formatTime(detail.parsedAt) }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatTime(detail.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ formatTime(detail.updatedAt) }}</el-descriptions-item>
        </el-descriptions>
      </section>

      <section class="card">
        <h2 class="card__title">结构化内容</h2>

        <el-descriptions v-if="content?.basic" :column="3" border>
          <el-descriptions-item label="姓名">{{ content.basic.name || '-' }}</el-descriptions-item>
          <el-descriptions-item label="手机号">{{ content.basic.phone || '-' }}</el-descriptions-item>
          <el-descriptions-item label="邮箱">{{ content.basic.email || '-' }}</el-descriptions-item>
          <el-descriptions-item label="所在城市">{{ content.basic.city || '-' }}</el-descriptions-item>
          <el-descriptions-item label="求职意向" :span="2">
            {{ content.basic.jobIntention || '-' }}
          </el-descriptions-item>
        </el-descriptions>
        <el-alert
          v-else
          type="info"
          :closable="false"
          show-icon
          title="尚未识别到基本信息"
          description="可点击「在线编辑」手工补全，保存后会生成新版本。"
        />

        <h3 class="card__subtitle">教育经历</h3>
        <el-table v-if="content?.education?.length" :data="content.education" border size="small">
          <el-table-column prop="school" label="学校" min-width="150" />
          <el-table-column prop="major" label="专业" min-width="130" />
          <el-table-column prop="degree" label="学历" width="90" />
          <el-table-column label="时间" width="200">
            <template #default="{ row }">{{ formatDateRange(row.startDate, row.endDate) }}</template>
          </el-table-column>
          <el-table-column prop="description" label="补充说明" min-width="200" show-overflow-tooltip />
        </el-table>
        <p v-else class="empty-text">未识别到教育经历</p>

        <h3 class="card__subtitle">实习 / 工作经历</h3>
        <el-table v-if="content?.experience?.length" :data="content.experience" border size="small">
          <el-table-column prop="company" label="单位" min-width="160" />
          <el-table-column prop="position" label="岗位" min-width="130" />
          <el-table-column label="时间" width="200">
            <template #default="{ row }">{{ formatDateRange(row.startDate, row.endDate) }}</template>
          </el-table-column>
          <el-table-column prop="description" label="工作内容" min-width="220" show-overflow-tooltip />
        </el-table>
        <p v-else class="empty-text">未识别到实习或工作经历</p>

        <h3 class="card__subtitle">项目经历</h3>
        <el-table v-if="content?.project?.length" :data="content.project" border size="small">
          <el-table-column prop="projectName" label="项目名称" min-width="180" />
          <el-table-column prop="role" label="担任角色" min-width="120" />
          <el-table-column label="时间" width="200">
            <template #default="{ row }">{{ formatDateRange(row.startDate, row.endDate) }}</template>
          </el-table-column>
          <el-table-column prop="description" label="项目描述" min-width="220" show-overflow-tooltip />
        </el-table>
        <p v-else class="empty-text">未识别到项目经历</p>

        <h3 class="card__subtitle">技能与自我评价</h3>
        <div class="skill-list">
          <el-tag
            v-for="skill in content?.skills ?? []"
            :key="skill"
            type="info"
            effect="plain"
            size="small"
          >
            {{ skill }}
          </el-tag>
          <span v-if="!(content?.skills?.length)" class="empty-text">未识别到技能关键词</span>
        </div>
        <p class="paragraph">{{ content?.selfEvaluation || '暂无自我评价' }}</p>
      </section>

      <section class="card">
        <div class="card__header">
          <h2 class="card__title">AI 诊断报告</h2>
          <div class="diagnose-bar">
            <el-input
              v-model="targetPosition"
              placeholder="目标岗位，例如：Java 后端开发实习生"
              maxlength="100"
              style="width: 300px"
            />
            <AppButton
              v-if="canDiagnose && isStudent"
              type="primary"
              :loading="diagnosing"
              @click="handleDiagnose"
            >
              {{ diagnosis ? '重新诊断' : '开始诊断' }}
            </AppButton>
          </div>
        </div>

        <template v-if="diagnosis">
          <div class="diagnosis-panel">
            <div class="diagnosis-panel__score">
              <el-progress
                type="dashboard"
                :percentage="Math.min(100, Number(diagnosis.score))"
                :width="130"
              />
              <span>综合得分</span>
            </div>
            <div class="diagnosis-panel__body">
              <p class="paragraph"><strong>整体评价：</strong>{{ diagnosis.summary || '-' }}</p>
              <p class="paragraph">
                <strong>目标岗位：</strong>{{ diagnosis.targetPosition || '未指定' }} ·
                <span>诊断时间：{{ formatTime(diagnosis.createdAt) }}</span>
              </p>
              <el-table :data="diagnosis.dimensions" border size="small">
                <el-table-column prop="name" label="维度" width="140" />
                <el-table-column prop="score" label="得分" width="90" align="center" />
                <el-table-column prop="comment" label="说明" min-width="220" show-overflow-tooltip />
              </el-table>
            </div>
          </div>

          <div class="advice-grid">
            <div class="advice-card advice-card--good">
              <h4>简历优势</h4>
              <ul>
                <li v-for="(item, index) in diagnosis.advantages" :key="`a-${index}`">{{ item }}</li>
              </ul>
            </div>
            <div class="advice-card advice-card--warn">
              <h4>待改进项</h4>
              <ul>
                <li v-for="(item, index) in diagnosis.weaknesses" :key="`w-${index}`">{{ item }}</li>
              </ul>
            </div>
            <div class="advice-card advice-card--plan">
              <h4>修改建议</h4>
              <ul>
                <li v-for="(item, index) in diagnosis.suggestions" :key="`s-${index}`">{{ item }}</li>
              </ul>
            </div>
          </div>

          <div class="source-bar">
            <el-tag :type="diagnosis.sourceType === 'AI' ? 'success' : 'info'" effect="plain" size="small">
              {{ DIAGNOSIS_SOURCE_LABELS[diagnosis.sourceType] || diagnosis.sourceType }}
            </el-tag>
            <span v-if="diagnosis.modelName">模型 / 规则：{{ diagnosis.modelName }}</span>
            <span>{{ diagnosis.disclaimer || '' }}</span>
          </div>
        </template>
        <el-alert
          v-else
          type="info"
          :closable="false"
          show-icon
          title="还没有诊断报告"
          description="填写目标岗位后点击「开始诊断」，系统会结合简历内容给出得分与修改建议。"
        />
      </section>

      <section class="card">
        <h2 class="card__title">历史版本</h2>
        <el-timeline v-if="versions.length">
          <el-timeline-item
            v-for="item in versions"
            :key="item.versionNo"
            :timestamp="formatTime(item.createdAt)"
            placement="top"
          >
            <div class="version-row">
              <span>v{{ item.versionNo }} · 模板 {{ item.templateCode }}</span>
              <AppButton text type="primary" @click="openVersion(item)">查看该版本</AppButton>
            </div>
          </el-timeline-item>
        </el-timeline>
        <p v-else class="empty-text">暂无历史版本</p>

        <el-collapse class="raw-text">
          <el-collapse-item title="查看简历原文（解析提取文本）" name="raw">
            <pre class="raw-text__body">{{ detail.rawText || '暂无解析原文' }}</pre>
          </el-collapse-item>
        </el-collapse>
      </section>
    </template>

    <section v-else-if="!idValid" class="card empty-state">
      <p class="empty-state__text">还没有选择简历：请到「我的简历」列表里点某一份的「详情」。</p>
      <AppButton type="primary" @click="goBack">去我的简历</AppButton>
    </section>
    <section v-else class="card empty-state">
      <p class="empty-state__text">简历不存在，或已被删除。</p>
      <AppButton type="primary" @click="goBack">返回我的简历</AppButton>
    </section>

    <AppDialog
      v-model="versionVisible"
      :title="`历史版本 v${versionNo ?? ''}`"
      width="720px"
      :show-footer="false"
    >
      <div v-loading="versionLoading" class="version-detail">
        <template v-if="versionContent">
          <p><strong>模板：</strong>{{ versionContent.templateCode }}</p>
          <p><strong>姓名：</strong>{{ versionContent.basic?.name || '-' }}</p>
          <p><strong>求职意向：</strong>{{ versionContent.basic?.jobIntention || '-' }}</p>
          <p><strong>技能：</strong>{{ versionContent.skills.join('、') || '-' }}</p>
          <p><strong>教育经历：</strong>{{ versionContent.education.length }} 条</p>
          <p><strong>实习 / 工作经历：</strong>{{ versionContent.experience.length }} 条</p>
          <p><strong>项目经历：</strong>{{ versionContent.project.length }} 条</p>
          <p><strong>自我评价：</strong>{{ versionContent.selfEvaluation || '-' }}</p>
        </template>
      </div>
    </AppDialog>
  </div>
</template>

<style scoped>
.page-shell {
  min-height: 240px;
}

.empty-state {
  text-align: center;
}

.empty-state__text {
  margin-bottom: 16px;
  color: #606266;
}

.card {
  padding: 20px;
  margin-bottom: 18px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #fff;
}

.card__header {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card__title {
  margin: 0 0 14px;
  color: #182230;
  font-size: 17px;
}

.card__header .card__title {
  margin-bottom: 0;
}

.card__subtitle {
  margin: 22px 0 10px;
  color: #344054;
  font-size: 14px;
  font-weight: 600;
}

.block-gap {
  margin-bottom: 16px;
}

.empty-text {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.paragraph {
  margin: 10px 0 0;
  color: #344054;
  font-size: 14px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.skill-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.diagnose-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.diagnosis-panel {
  display: grid;
  grid-template-columns: 150px minmax(0, 1fr);
  gap: 18px;
  padding: 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fbfdff;
}

.diagnosis-panel__score {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--app-text-secondary);
  font-size: 13px;
}

.advice-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 14px;
  margin-top: 16px;
}

.advice-card {
  padding: 14px 16px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.advice-card h4 {
  margin: 0 0 8px;
  font-size: 14px;
  color: #182230;
}

.advice-card ul {
  margin: 0;
  padding-left: 18px;
  color: #344054;
  font-size: 13px;
  line-height: 1.8;
}

.advice-card--good {
  border-left: 3px solid #2f9e44;
}

.advice-card--warn {
  border-left: 3px solid #e8590c;
}

.advice-card--plan {
  border-left: 3px solid #1c7ed6;
}

.source-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.version-row {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #344054;
  font-size: 13px;
}

.raw-text {
  margin-top: 18px;
}

.raw-text__body {
  max-height: 320px;
  padding: 12px;
  margin: 0;
  overflow: auto;
  border-radius: 8px;
  background: #f6f8fa;
  color: #344054;
  font-size: 12px;
  line-height: 1.7;
  white-space: pre-wrap;
}

.version-detail p {
  margin: 6px 0;
  color: #344054;
  font-size: 13px;
  line-height: 1.7;
}

@media (max-width: 900px) {
  .diagnosis-panel {
    grid-template-columns: 1fr;
  }
}
</style>