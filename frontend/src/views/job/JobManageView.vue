<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElDatePicker,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
  type FormInstance,
  type FormRules
} from 'element-plus'

import { jobApi } from '@/api/job'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  APPLICATION_STATUS_OPTIONS,
  JOB_STATUS_OPTIONS,
  type ApplicationStatus,
  type CompanyOption,
  type JobApplicationItem,
  type JobPostItem,
  type JobPostPayload,
  type JobStatus
} from '@/types/job'

const vLoading = ElLoading.directive

const authStore = useAuthStore()
const canView = computed(() => authStore.hasPermission('page.job.management'))
const canCreate = computed(() => authStore.hasPermission('api.job.create'))
const canUpdate = computed(() => authStore.hasPermission('api.job.update'))
const canDelete = computed(() => authStore.hasPermission('api.job.delete'))
const canReviewApplications = computed(() => authStore.hasPermission('api.job.application.page'))

interface JobFormState {
  companyId: number | null
  jobName: string
  jobType: string
  city: string
  educationRequirement: string
  salaryMin: number | null
  salaryMax: number | null
  jobDescription: string
  requirements: string
  deadline: string | null
  status: JobStatus
}

const loading = ref(false)
const jobs = ref<JobPostItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({
  keyword: '',
  status: ''
})

const companies = ref<CompanyOption[]>([])
const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<JobFormState>(createEmptyForm())

const rules: FormRules = {
  jobName: [{ required: true, message: '请输入岗位名称', trigger: 'blur' }],
  companyId: [{ required: true, message: '请选择所属企业', trigger: 'change' }]
}

const applicationsVisible = ref(false)
const applicationsLoading = ref(false)
const applications = ref<JobApplicationItem[]>([])
const applicationsTotal = ref(0)
const applicationPage = ref(1)
const applicationSize = ref(10)
const currentJobName = ref('')
const currentJobId = ref<number | null>(null)
const statusDraft = reactive<Record<number, ApplicationStatus>>({})

function createEmptyForm(): JobFormState {
  return {
    companyId: null,
    jobName: '',
    jobType: '实习',
    city: '',
    educationRequirement: '',
    salaryMin: null,
    salaryMax: null,
    jobDescription: '',
    requirements: '',
    deadline: null,
    status: 'DRAFT'
  }
}

function toPayload(row: JobPostItem, status: JobStatus): JobPostPayload {
  return {
    companyId: row.companyId,
    jobName: row.jobName,
    jobType: row.jobType,
    city: row.city,
    educationRequirement: row.educationRequirement,
    salaryMin: row.salaryMin,
    salaryMax: row.salaryMax,
    jobDescription: row.jobDescription,
    requirements: row.requirements,
    deadline: row.deadline,
    status
  }
}

function buildFormPayload(): JobPostPayload {
  return {
    companyId: form.companyId,
    jobName: form.jobName.trim(),
    jobType: form.jobType || null,
    city: form.city.trim() || null,
    educationRequirement: form.educationRequirement.trim() || null,
    salaryMin: form.salaryMin,
    salaryMax: form.salaryMax,
    jobDescription: form.jobDescription.trim() || null,
    requirements: form.requirements.trim() || null,
    deadline: form.deadline,
    status: form.status
  }
}

async function loadJobs() {
  loading.value = true
  try {
    const result = await jobApi.pageJobs({
      keyword: query.keyword || undefined,
      status: query.status || undefined,
      mine: true,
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

async function loadCompanies() {
  try {
    companies.value = await jobApi.listCompanies()
  } catch {
    companies.value = []
  }
}

function handleSearch() {
  page.value = 1
  void loadJobs()
}

function handleReset() {
  query.keyword = ''
  query.status = ''
  page.value = 1
  void loadJobs()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  void loadJobs()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, createEmptyForm())
  if (companies.value.length === 1) {
    form.companyId = companies.value[0].id
  }
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

function openEdit(row: JobPostItem) {
  editingId.value = row.id
  Object.assign(form, {
    companyId: row.companyId,
    jobName: row.jobName,
    jobType: row.jobType ?? '',
    city: row.city ?? '',
    educationRequirement: row.educationRequirement ?? '',
    salaryMin: row.salaryMin,
    salaryMax: row.salaryMax,
    jobDescription: row.jobDescription ?? '',
    requirements: row.requirements ?? '',
    deadline: row.deadline,
    status: row.status
  })
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  saving.value = true
  try {
    if (editingId.value === null) {
      await jobApi.createJob(buildFormPayload())
      ElMessage.success('岗位已保存')
    } else {
      await jobApi.updateJob(editingId.value, buildFormPayload())
      ElMessage.success('岗位已更新')
    }
    dialogVisible.value = false
    void loadJobs()
  } catch {
    // 错误信息已由请求拦截器统一提示
  } finally {
    saving.value = false
  }
}

async function changeStatus(row: JobPostItem, status: JobStatus) {
  try {
    await jobApi.updateJob(row.id, toPayload(row, status))
    ElMessage.success(status === 'PUBLISHED' ? '岗位已发布' : '岗位已关闭')
    void loadJobs()
  } catch {
    // 错误信息已由请求拦截器统一提示
  }
}

async function removeJob(row: JobPostItem) {
  try {
    await ElMessageBox.confirm(`确认删除岗位「${row.jobName}」吗？`, '删除岗位', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await jobApi.deleteJob(row.id)
    ElMessage.success('岗位已删除')
    void loadJobs()
  } catch {
    // 错误信息已由请求拦截器统一提示
  }
}

async function openApplications(row: JobPostItem) {
  currentJobId.value = row.id
  currentJobName.value = row.jobName
  applicationPage.value = 1
  applicationsVisible.value = true
  await loadApplications()
}

async function loadApplications() {
  if (currentJobId.value === null) {
    return
  }
  applicationsLoading.value = true
  try {
    const result = await jobApi.pageApplications({
      jobId: currentJobId.value,
      page: applicationPage.value,
      size: applicationSize.value
    })
    applications.value = result.records
    applicationsTotal.value = result.total
    result.records.forEach((item) => {
      statusDraft[item.id] = item.status
    })
  } catch {
    applications.value = []
    applicationsTotal.value = 0
  } finally {
    applicationsLoading.value = false
  }
}

function handleApplicationPageChange(currentPage: number, pageSize: number) {
  applicationPage.value = currentPage
  applicationSize.value = pageSize
  void loadApplications()
}

async function saveApplicationStatus(row: JobApplicationItem) {
  const target = statusDraft[row.id]
  if (!target || target === row.status) {
    ElMessage.info('申请状态未发生变化')
    return
  }
  try {
    await jobApi.updateApplicationStatus(row.id, target)
    ElMessage.success('申请状态已更新')
    void loadApplications()
  } catch {
    statusDraft[row.id] = row.status
  }
}

onMounted(() => {
  void loadCompanies()
  if (canView.value) {
    void loadJobs()
  }
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="岗位管理"
      description="企业 HR 与辅导员发布、维护招聘岗位，并查看和处理岗位申请。"
    >
      <template #actions>
        <AppButton v-if="canCreate" type="primary" @click="openCreate">发布岗位</AppButton>
      </template>
    </AppPageHeader>

    <el-alert
      v-if="!canView"
      title="当前账号没有岗位管理页面权限；企业 HR、辅导员可维护岗位，院系管理员仅可查看。"
      type="warning"
      :closable="false"
      show-icon
      class="role-alert"
    />

    <template v-if="canView">
      <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="岗位名称 / 任职要求" clearable />
        </el-form-item>
        <el-form-item label="岗位状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
        </el-form-item>
      </AppSearch>

      <el-table v-loading="loading" :data="jobs" stripe border>
        <el-table-column prop="jobName" label="岗位名称" min-width="180" />
        <el-table-column prop="companyName" label="企业" min-width="140" />
        <el-table-column prop="city" label="城市" width="90" />
        <el-table-column prop="deadline" label="截止时间" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <AppStatusTag :status="row.status" :options="JOB_STATUS_OPTIONS" size="small" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="300" align="center">
          <template #default="{ row }">
            <AppButton v-if="canUpdate" text type="primary" @click="openEdit(row)">编辑</AppButton>
            <AppButton
              v-if="canUpdate && row.status !== 'PUBLISHED'"
              text
              type="success"
              @click="changeStatus(row, 'PUBLISHED')"
            >
              发布
            </AppButton>
            <AppButton
              v-else-if="canUpdate"
              text
              type="warning"
              @click="changeStatus(row, 'CLOSED')"
            >
              关闭
            </AppButton>
            <AppButton v-if="canReviewApplications" text type="primary" @click="openApplications(row)">查看申请</AppButton>
            <AppButton v-if="canDelete" text type="danger" @click="removeJob(row)">删除</AppButton>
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
    </template>

    <AppDialog
      v-model="dialogVisible"
      :title="editingId === null ? '发布岗位' : '编辑岗位'"
      width="760px"
      :confirm-loading="saving"
      @confirm="submitForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="所属企业" prop="companyId">
          <el-select v-model="form.companyId" placeholder="请选择企业" style="width: 100%">
            <el-option
              v-for="company in companies"
              :key="company.id"
              :label="company.companyName"
              :value="company.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="岗位名称" prop="jobName">
          <el-input v-model="form.jobName" maxlength="150" show-word-limit />
        </el-form-item>
        <el-form-item label="岗位类型">
          <el-select v-model="form.jobType" placeholder="请选择岗位类型" style="width: 100%">
            <el-option label="实习" value="实习" />
            <el-option label="全职" value="全职" />
            <el-option label="兼职" value="兼职" />
          </el-select>
        </el-form-item>
        <el-form-item label="工作城市">
          <el-input v-model="form.city" placeholder="如：杭州" />
        </el-form-item>
        <el-form-item label="学历要求">
          <el-select v-model="form.educationRequirement" placeholder="不限" clearable style="width: 100%">
            <el-option label="不限" value="" />
            <el-option label="大专" value="大专" />
            <el-option label="本科" value="本科" />
            <el-option label="硕士" value="硕士" />
            <el-option label="博士" value="博士" />
          </el-select>
        </el-form-item>
        <el-form-item label="薪资范围">
          <div class="salary-range">
            <el-input-number v-model="form.salaryMin" :min="0" :step="500" controls-position="right" />
            <span class="salary-range__split">至</span>
            <el-input-number v-model="form.salaryMax" :min="0" :step="500" controls-position="right" />
            <span class="salary-range__unit">元/月</span>
          </div>
        </el-form-item>
        <el-form-item label="截止时间">
          <el-date-picker
            v-model="form.deadline"
            type="datetime"
            value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="不填表示长期有效"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="岗位状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="草稿" value="DRAFT" />
            <el-option label="已发布" value="PUBLISHED" />
            <el-option label="已关闭" value="CLOSED" />
          </el-select>
        </el-form-item>
        <el-form-item label="岗位描述">
          <el-input v-model="form.jobDescription" type="textarea" :rows="3" maxlength="2000" show-word-limit />
        </el-form-item>
        <el-form-item label="任职要求">
          <el-input v-model="form.requirements" type="textarea" :rows="3" maxlength="2000" show-word-limit />
        </el-form-item>
      </el-form>
    </AppDialog>

    <AppDialog
      v-model="applicationsVisible"
      :title="`岗位申请 - ${currentJobName}`"
      width="860px"
      :show-footer="false"
    >
      <el-table v-loading="applicationsLoading" :data="applications" stripe border>
        <el-table-column prop="studentName" label="学生" width="120" />
        <el-table-column prop="studentNo" label="学号" width="120" />
        <el-table-column prop="appliedAt" label="申请时间" width="170" />
        <el-table-column label="当前状态" width="110">
          <template #default="{ row }">
            <AppStatusTag :status="row.status" :options="APPLICATION_STATUS_OPTIONS" size="small" />
          </template>
        </el-table-column>
        <el-table-column label="更新状态" width="150">
          <template #default="{ row }">
            <el-select v-model="statusDraft[row.id]" style="width: 120px">
              <el-option label="待处理" value="PENDING" />
              <el-option label="筛选中" value="REVIEWING" />
              <el-option label="面试中" value="INTERVIEW" />
              <el-option label="已录用" value="OFFERED" />
              <el-option label="未通过" value="REJECTED" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="{ row }">
            <AppButton text type="primary" @click="saveApplicationStatus(row)">保存</AppButton>
          </template>
        </el-table-column>
      </el-table>
      <div class="list-pagination">
        <el-pagination
          v-model:current-page="applicationPage"
          v-model:page-size="applicationSize"
          background
          layout="total, prev, pager, next"
          :total="applicationsTotal"
          @current-change="handleApplicationPageChange"
        />
      </div>
      <p class="applications-tip">
        <el-tag type="info" effect="plain" size="small">提示</el-tag>
        状态流转需符合招聘流程：待处理 → 筛选中 → 面试中 → 已录用 / 未通过。
      </p>
    </AppDialog>
  </div>
</template>

<style scoped>
.role-alert {
  margin-bottom: 16px;
}

.list-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.salary-range {
  display: flex;
  align-items: center;
  gap: 8px;
}

.salary-range__split,
.salary-range__unit {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.applications-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}
</style>
