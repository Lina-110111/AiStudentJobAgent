<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElDatePicker,
  ElEmpty,
  ElForm,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn
} from 'element-plus'

import { internshipApi } from '@/api/internship'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import { useAuthStore } from '@/stores/auth'
import type { InternshipListItem, InternshipLogItem } from '@/types/internship'

const authStore = useAuthStore()

const vLoading = ElLoading.directive

const canView = computed(() => authStore.hasPermission('page.internship.log'))
const canCreate = computed(() => authStore.hasPermission('api.internship.log.create'))
const canReview = computed(() => authStore.hasPermission('api.internship.log.review'))

const appsLoading = ref(false)
const apps = ref<InternshipListItem[]>([])
const selectedId = ref<number | null>(null)

const logs = ref<InternshipLogItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)

const logDialog = ref(false)
const logSaving = ref(false)
const logForm = reactive({ logDate: '', content: '' })

const reviewDialog = ref(false)
const reviewSaving = ref(false)
const reviewTarget = ref<InternshipLogItem | null>(null)
const reviewComment = ref('')

const selectedApp = computed(() => apps.value.find((item) => item.id === selectedId.value) ?? null)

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

async function loadLogs() {
  if (!selectedId.value) {
    logs.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const result = await internshipApi.pageLogs(selectedId.value, {
      page: page.value,
      size: size.value
    })
    logs.value = result.records
    total.value = result.total
  } catch {
    logs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleAppChange() {
  page.value = 1
  void loadLogs()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  void loadLogs()
}

function openLogDialog() {
  logForm.logDate = new Date().toISOString().slice(0, 10)
  logForm.content = ''
  logDialog.value = true
}

async function submitLog() {
  if (!selectedId.value) {
    return
  }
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
    await internshipApi.addLog(selectedId.value, {
      logDate: logForm.logDate,
      content: logForm.content.trim()
    })
    ElMessage.success('实习日志已提交')
    logDialog.value = false
    page.value = 1
    await loadLogs()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    logSaving.value = false
  }
}

function openReview(row: InternshipLogItem) {
  reviewTarget.value = row
  reviewComment.value = row.reviewComment ?? ''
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

onMounted(async () => {
  if (!canView.value) {
    return
  }
  await loadApps()
  await loadLogs()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="实习日志"
      description="实习审批通过后，学生按天记录实习内容；企业导师、辅导员与院系管理员可批阅日志。"
    >
      <template #actions>
        <AppButton
          v-if="canCreate && selectedApp"
          type="primary"
          @click="openLogDialog"
        >
          提交日志
        </AppButton>
      </template>
    </AppPageHeader>

    <el-alert
      v-if="!canView"
      title="当前账号没有实习日志页面权限。"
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
            :label="`${item.companyName} · ${item.positionName}（${item.startDate || '—'} 至 ${item.endDate || '—'}）`"
            :value="item.id"
          />
        </el-select>
        <span v-if="selectedApp" class="toolbar__meta">
          共 {{ total }} 篇日志
        </span>
      </section>

      <el-empty
        v-if="!appsLoading && !apps.length"
        description="暂无审批通过的实习；审批通过后才能记录实习日志"
      />

      <template v-if="selectedId">
        <el-table v-loading="loading" :data="logs" stripe border>
          <el-table-column prop="logDate" label="日期" width="120" />
          <el-table-column prop="content" label="日志内容" min-width="320" show-overflow-tooltip />
          <el-table-column label="批阅意见" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span v-if="row.reviewComment">{{ row.reviewComment }}</span>
              <span v-else class="muted">待批阅</span>
            </template>
          </el-table-column>
          <el-table-column prop="reviewerName" label="批阅人" width="110" />
          <el-table-column prop="reviewedAt" label="批阅时间" width="170" />
          <el-table-column v-if="canReview" label="操作" width="90" align="center" fixed="right">
            <template #default="{ row }">
              <AppButton text type="primary" @click="openReview(row)">批阅</AppButton>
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
    </template>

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
            placeholder="今天完成了什么、收获与问题"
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
          />
        </el-form-item>
      </el-form>
    </AppDialog>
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

.toolbar__meta {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.list-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.muted {
  color: var(--app-text-secondary);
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
