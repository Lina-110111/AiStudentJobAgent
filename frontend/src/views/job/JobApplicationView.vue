<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElFormItem,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn
} from 'element-plus'

import { jobApi } from '@/api/job'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  APPLICATION_STATUS_OPTIONS,
  type ApplicationStatus,
  type JobApplicationItem
} from '@/types/job'

const vLoading = ElLoading.directive

const authStore = useAuthStore()
const isStudent = computed(() => authStore.hasRole('STUDENT'))
const canView = computed(() => authStore.hasPermission('page.job.applications'))
const canReview = computed(() => authStore.hasPermission('api.job.application.status'))
const allowWithdraw = computed(() => authStore.hasPermission('api.job.application.withdraw'))

const loading = ref(false)
const applications = ref<JobApplicationItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({
  status: ''
})
const statusDraft = reactive<Record<number, ApplicationStatus>>({})

function loadApplications() {
  if (!canView.value) {
    return
  }
  loading.value = true
  jobApi
    .pageApplications({
      status: query.status || undefined,
      page: page.value,
      size: size.value
    })
    .then((result) => {
      applications.value = result.records
      total.value = result.total
      result.records.forEach((item) => {
        statusDraft[item.id] = item.status
      })
    })
    .catch(() => {
      applications.value = []
      total.value = 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleSearch() {
  page.value = 1
  loadApplications()
}

function handleReset() {
  query.status = ''
  page.value = 1
  loadApplications()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  loadApplications()
}

async function withdraw(row: JobApplicationItem) {
  try {
    await ElMessageBox.confirm(`确认撤回对「${row.jobName}」的申请吗？`, '撤回申请', {
      type: 'warning',
      confirmButtonText: '确认撤回',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await jobApi.withdrawApplication(row.id)
    ElMessage.success('申请已撤回')
    loadApplications()
  } catch {
    // 错误信息已由请求拦截器统一提示
  }
}

async function saveStatus(row: JobApplicationItem) {
  const target = statusDraft[row.id]
  if (!target || target === row.status) {
    ElMessage.info('申请状态未发生变化')
    return
  }
  try {
    await jobApi.updateApplicationStatus(row.id, target)
    ElMessage.success('申请状态已更新')
    loadApplications()
  } catch {
    statusDraft[row.id] = row.status
  }
}

function canWithdraw(row: JobApplicationItem) {
  return row.status === 'PENDING' || row.status === 'REVIEWING'
}

onMounted(() => {
  loadApplications()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      :title="isStudent ? '我的岗位申请' : '岗位申请管理'"
      :description="
        isStudent
          ? '查看本人岗位申请的审核进度，待处理或筛选中的申请可以撤回。'
          : '查看并处理岗位申请状态，状态流转需符合招聘流程。'
      "
    >
      <template #actions>
        <AppButton :loading="loading" @click="loadApplications">刷新列表</AppButton>
      </template>
    </AppPageHeader>

    <el-alert
      v-if="!canView"
      title="当前账号缺少岗位申请权限，请使用学生、企业 HR 或辅导员账号登录。"
      type="warning"
      :closable="false"
      show-icon
      class="role-alert"
    />

    <template v-else>
      <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
        <el-form-item label="申请状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 180px">
            <el-option label="待处理" value="PENDING" />
            <el-option label="筛选中" value="REVIEWING" />
            <el-option label="面试中" value="INTERVIEW" />
            <el-option label="已录用" value="OFFERED" />
            <el-option label="未通过" value="REJECTED" />
            <el-option label="已撤回" value="WITHDRAWN" />
          </el-select>
        </el-form-item>
      </AppSearch>

      <el-table v-loading="loading" :data="applications" stripe border>
        <el-table-column prop="jobName" label="岗位名称" min-width="180" />
        <el-table-column prop="companyName" label="企业" min-width="130" />
        <el-table-column v-if="!isStudent" prop="studentName" label="学生" width="110" />
        <el-table-column v-if="!isStudent" prop="studentNo" label="学号" width="120" />
        <el-table-column label="投递简历" min-width="150">
          <template #default="{ row }">
            <span v-if="row.resumeId">简历 #{{ row.resumeId }} · 版本 ID {{ row.resumeVersionId ?? '-' }}</span>
            <span v-else class="muted">未关联</span>
          </template>
        </el-table-column>
        <el-table-column prop="appliedAt" label="申请时间" width="170" />
        <el-table-column label="申请状态" width="110">
          <template #default="{ row }">
            <AppStatusTag :status="row.status" :options="APPLICATION_STATUS_OPTIONS" size="small" />
          </template>
        </el-table-column>
        <el-table-column v-if="allowWithdraw" label="操作" width="110" align="center">
          <template #default="{ row }">
            <AppButton
              v-if="canWithdraw(row)"
              text
              type="danger"
              @click="withdraw(row)"
            >
              撤回申请
            </AppButton>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column v-if="canReview" label="更新状态" width="160">
          <template #default="{ row }">
            <el-select v-model="statusDraft[row.id]" style="width: 130px">
              <el-option label="待处理" value="PENDING" />
              <el-option label="筛选中" value="REVIEWING" />
              <el-option label="面试中" value="INTERVIEW" />
              <el-option label="已录用" value="OFFERED" />
              <el-option label="未通过" value="REJECTED" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column v-if="canReview" label="操作" width="100" align="center">
          <template #default="{ row }">
            <AppButton text type="primary" @click="saveStatus(row)">保存</AppButton>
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

.muted {
  color: var(--app-text-secondary);
}
</style>
