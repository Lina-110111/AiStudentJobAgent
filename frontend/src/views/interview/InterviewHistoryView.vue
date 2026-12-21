<!--
  【AI 面试训练模块】面试历史页
  功能：分页展示当前学生的训练记录与平均分，支持按场景、状态筛选。
  逻辑：切换筛选或分页重新请求；点击行按状态跳到答题页或报告页。
-->

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElFormItem,
  ElLoading,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn
} from 'element-plus'

import { interviewApi } from '@/api/interview'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import {
  INTERVIEW_SCENE_LABELS,
  INTERVIEW_SCENE_OPTIONS,
  INTERVIEW_STATUS_OPTIONS,
  type InterviewSessionListItem,
  type InterviewStatus
} from '@/types/interview'

const router = useRouter()

const vLoading = ElLoading.directive

const loading = ref(false)
const rows = ref<InterviewSessionListItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ sceneType: '', status: '' })

const statusOptions = computed(() =>
  (Object.keys(INTERVIEW_STATUS_OPTIONS) as InterviewStatus[]).map((value) => ({
    value,
    label: INTERVIEW_STATUS_OPTIONS[value].label
  }))
)

async function loadRows() {
  loading.value = true
  try {
    const result = await interviewApi.page({
      page: page.value,
      size: size.value,
      sceneType: query.sceneType || undefined,
      status: query.status || undefined
    })
    rows.value = result.records
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadRows()
}

function handleReset() {
  query.sceneType = ''
  query.status = ''
  handleSearch()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  loadRows()
}

function openReport(row: InterviewSessionListItem) {
  router.push({ name: 'interview-report', params: { id: row.id } })
}

function continueTraining(row: InterviewSessionListItem) {
  router.push({ name: 'interview-room', params: { id: row.id } })
}

function formatTime(value: string | null) {
  if (!value) {
    return '-'
  }
  return new Date(value).toLocaleString('zh-CN', { hour12: false })
}

onMounted(loadRows)
</script>

<template>
  <section>
    <AppPageHeader
      title="面试历史记录"
      description="查看历史训练场次、综合得分与完成状态，可继续未完成的训练或回顾报告。"
    >
      <template #actions>
        <AppButton type="primary" @click="router.push({ name: 'interview-create' })">
          新建面试训练
        </AppButton>
      </template>
    </AppPageHeader>

    <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
      <el-form-item label="面试场景">
        <el-select v-model="query.sceneType" placeholder="全部场景" clearable style="width: 160px">
          <el-option
            v-for="option in INTERVIEW_SCENE_OPTIONS"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="训练状态">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 160px">
          <el-option
            v-for="option in statusOptions"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
        </el-select>
      </el-form-item>
    </AppSearch>

    <el-table v-loading="loading" :data="rows" stripe border>
      <el-table-column label="面试场景" width="120">
        <template #default="{ row }">{{ INTERVIEW_SCENE_LABELS[row.sceneType] }}</template>
      </el-table-column>
      <el-table-column prop="position" label="目标岗位" min-width="160">
        <template #default="{ row }">{{ row.position || '未指定' }}</template>
      </el-table-column>
      <el-table-column prop="questionCount" label="题量" width="80" align="center" />
      <el-table-column label="综合得分" width="110" align="center">
        <template #default="{ row }">
          {{ row.totalScore === null || row.totalScore === undefined ? '-' : row.totalScore }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110" align="center">
        <template #default="{ row }">
          <AppStatusTag :status="row.status" :options="INTERVIEW_STATUS_OPTIONS" size="small" />
        </template>
      </el-table-column>
      <el-table-column label="创建时间" width="180">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="180" align="center">
        <template #default="{ row }">
          <AppButton
            v-if="row.status === 'IN_PROGRESS'"
            text
            type="primary"
            @click="continueTraining(row)"
          >
            继续训练
          </AppButton>
          <AppButton v-else text type="primary" @click="openReport(row)">查看报告</AppButton>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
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
  </section>
</template>

<style scoped>
.pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}
</style>
