<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  ElButton,
  ElDatePicker,
  ElDescriptions,
  ElDescriptionsItem,
  ElDrawer,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag
} from 'element-plus'

import { auditApi } from '@/api/audit'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import type { OperationLogRow, OperationLogSummary } from '@/types/audit'

// 项目没有全局注册 Element Plus（main.ts 只装 pinia/router），
// 所以 v-loading 不会自动可用，这里把官方指令注册成本组件局部指令。
const vLoading = ElLoading.directive

const loading = ref(false)
const route = useRoute()

/**
 * 是否"仅本人"视图：学生、企业 HR 走 /my/operation-logs，只看自己账号的操作。
 * 真正的数据范围由后端按角色强制收敛，这里只影响文案和筛选项。
 */
const selfOnly = computed(() => route.meta.selfOnly === true)
const pageTitle = computed(() => (selfOnly.value ? '我的操作记录' : '操作日志'))
const pageDescription = computed(() =>
  selfOnly.value
    ? '你账号下每一次写操作的记录：做了什么、成功还是失败、耗时多少。出了问题时把 TraceId 报给管理员，就能直接定位到日志文件里的那一次请求。'
    : '记录每一次写操作的操作人、结果、耗时和 TraceId。日志由 AOP 异步落库，只读不可改；排查线上问题时用 TraceId 就能把页面操作和运行日志、ELK 对上。'
)

const rows = ref<OperationLogRow[]>([])
const total = ref(0)
const summary = ref<OperationLogSummary>({
  totalAll: 0,
  todayTotal: 0,
  todayFailed: 0,
  todayAvgCostMs: 0
})

const query = reactive({
  page: 1,
  size: 10,
  operatorUserId: undefined as number | undefined,
  operationType: '',
  targetType: '',
  result: '',
  keyword: '',
  range: [] as string[]
})

const detailVisible = ref(false)
const current = ref<OperationLogRow | null>(null)

/** 已打点的操作类型，允许手输（新模块接入后不用改代码） */
const actionOptions = [
  { label: '文件 · 初始化分片（含秒传判定）', value: 'FILE.INIT_CHUNK_UPLOAD' },
  { label: '文件 · 上传分片', value: 'FILE.UPLOAD_CHUNK' },
  { label: '文件 · 合并分片', value: 'FILE.MERGE_FILE_CHUNK' },
  { label: '简历 · 上传', value: 'RESUME.UPLOAD_RESUME' },
  { label: '简历 · 编辑', value: 'RESUME.UPDATE_RESUME' },
  { label: '简历 · 删除', value: 'RESUME.DELETE_RESUME' },
  { label: '简历 · AI 诊断', value: 'RESUME.DIAGNOSE_RESUME' }
]

const targetTypeOptions = ['file', 'resume']

const failedCount = computed(() => rows.value.filter((row) => row.successText === 'false').length)

const detailPretty = computed(() => {
  const raw = current.value?.detailJson
  if (!raw) {
    return ''
  }
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
})

function isFailed(row: OperationLogRow) {
  return row.successText === 'false'
}

function rowClassName({ row }: { row: OperationLogRow }) {
  return isFailed(row) ? 'log-row--failed' : ''
}

function formatTime(value: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 19)
}

function operatorLabel(row: OperationLogRow) {
  if (row.operatorName || row.operatorUsername) {
    return row.operatorName || row.operatorUsername || '-'
  }
  return row.operatorUserId ? `用户 #${row.operatorUserId}` : '匿名'
}

function targetLabel(row: OperationLogRow) {
  if (!row.targetType) {
    return '-'
  }
  return row.targetId ? `${row.targetType} #${row.targetId}` : row.targetType
}

async function loadSummary() {
  try {
    summary.value = await auditApi.summary()
  } catch {
    // 统计失败不影响列表，保持静默
  }
}

async function loadRows() {
  loading.value = true
  try {
    const [startTime, endTime] = query.range ?? []
    const result = await auditApi.page({
      page: query.page,
      size: query.size,
      operatorUserId: query.operatorUserId || undefined,
      operationType: query.operationType.trim() || undefined,
      targetType: query.targetType || undefined,
      result: query.result || undefined,
      keyword: query.keyword.trim() || undefined,
      startTime: startTime || undefined,
      endTime: endTime || undefined
    })
    rows.value = result.records
    total.value = result.total
  } finally {
    loading.value = false
  }
}

async function reload() {
  await Promise.all([loadRows(), loadSummary()])
}

function search() {
  query.page = 1
  void reload()
}

function resetQuery() {
  query.operatorUserId = undefined
  query.operationType = ''
  query.targetType = ''
  query.result = ''
  query.keyword = ''
  query.range = []
  query.page = 1
  void reload()
}

function openDetail(row: OperationLogRow) {
  current.value = row
  detailVisible.value = true
}

async function copyTraceId(traceId: string | null) {
  if (!traceId) {
    ElMessage.warning('这条日志没有 traceId')
    return
  }
  try {
    await navigator.clipboard.writeText(traceId)
    ElMessage.success('traceId 已复制，可直接去日志文件或 ELK 里搜')
  } catch {
    ElMessage.warning(`复制失败，请手动选择：${traceId}`)
  }
}

onMounted(reload)
</script>

<template>
  <div class="page-shell">
    <AppPageHeader :title="pageTitle" :description="pageDescription">
      <template #actions>
        <el-tag :type="selfOnly ? 'warning' : 'success'" effect="plain">
          数据范围：{{ selfOnly ? '仅本人' : '全部用户' }}
        </el-tag>
        <AppButton :loading="loading" @click="reload">刷新</AppButton>
      </template>
    </AppPageHeader>

    <div class="stat-grid">
      <div class="stat-card">
        <span class="stat-card__label">今日操作</span>
        <strong class="stat-card__value">{{ summary.todayTotal }}</strong>
        <span class="stat-card__hint">累计 {{ summary.totalAll }} 条{{ selfOnly ? '（仅本人）' : '' }}</span>
      </div>
      <div class="stat-card" :class="{ 'stat-card--danger': summary.todayFailed > 0 }">
        <span class="stat-card__label">今日失败</span>
        <strong class="stat-card__value">{{ summary.todayFailed }}</strong>
        <span class="stat-card__hint">当前页失败 {{ failedCount }} 条</span>
      </div>
      <div class="stat-card">
        <span class="stat-card__label">今日平均耗时</span>
        <strong class="stat-card__value">{{ summary.todayAvgCostMs ?? 0 }}<small> ms</small></strong>
        <span class="stat-card__hint">接口本身的执行时间</span>
      </div>
      <div class="stat-card">
        <span class="stat-card__label">查询结果</span>
        <strong class="stat-card__value">{{ total }}</strong>
        <span class="stat-card__hint">符合当前筛选条件</span>
      </div>
    </div>

    <AppSearch :loading="loading" label-width="76px" @search="search" @reset="resetQuery">
      <el-form-item label="操作类型">
        <el-select
          v-model="query.operationType"
          clearable
          filterable
          allow-create
          default-first-option
          placeholder="全部"
          style="width: 220px"
        >
          <el-option
            v-for="item in actionOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="目标类型">
        <el-select v-model="query.targetType" clearable placeholder="全部" style="width: 120px">
          <el-option v-for="item in targetTypeOptions" :key="item" :label="item" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item label="结果">
        <el-select v-model="query.result" clearable placeholder="全部" style="width: 110px">
          <el-option label="成功" value="SUCCESS" />
          <el-option label="失败" value="FAILURE" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="!selfOnly" label="操作人ID">
        <el-input v-model.number="query.operatorUserId" clearable placeholder="全部" style="width: 120px" />
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" clearable placeholder="操作类型 / 账号 / IP / TraceId" style="width: 240px" />
      </el-form-item>
      <el-form-item label="时间范围">
        <el-date-picker
          v-model="query.range"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          style="width: 360px"
        />
      </el-form-item>
    </AppSearch>

    <el-table
      v-loading="loading"
      :data="rows"
      :row-class-name="rowClassName"
      stripe
      border
      :empty-text="
        selfOnly
          ? '暂无操作记录：目前文件上传、简历相关操作已接入日志打点，做过这些操作后这里就会出现记录'
          : '暂无日志，去别的页面做一次写操作就会有了'
      "
    >
      <el-table-column label="时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
      </el-table-column>
      <el-table-column v-if="!selfOnly" label="操作人" min-width="130">
        <template #default="{ row }">
          <div class="operator">
            <span>{{ operatorLabel(row) }}</span>
            <small v-if="row.operatorUserId">#{{ row.operatorUserId }}</small>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="操作类型" min-width="190">
        <template #default="{ row }">
          <el-tag type="info" effect="plain">{{ row.operationType }}</el-tag>
          <div v-if="row.description" class="cell-hint">{{ row.description }}</div>
        </template>
      </el-table-column>
      <el-table-column label="目标" width="130">
        <template #default="{ row }">{{ targetLabel(row) }}</template>
      </el-table-column>
      <el-table-column label="结果" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="isFailed(row) ? 'danger' : 'success'">
            {{ isFailed(row) ? '失败' : '成功' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="耗时" width="90" align="right">
        <template #default="{ row }">{{ row.costMs ?? '-' }}<small v-if="row.costMs !== null"> ms</small></template>
      </el-table-column>
      <el-table-column label="IP" width="130">
        <template #default="{ row }">{{ row.ipAddress || '-' }}</template>
      </el-table-column>
      <el-table-column label="TraceId" min-width="150">
        <template #default="{ row }">
          <el-button v-if="row.traceId" link type="primary" @click="copyTraceId(row.traceId)">
            {{ row.traceId.slice(0, 12) }}…
          </el-button>
          <span v-else class="cell-hint">-</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right" align="center">
        <template #default="{ row }">
          <AppButton text type="primary" @click="openDetail(row)">详情</AppButton>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        @change="loadRows"
      />
    </div>

    <el-drawer v-model="detailVisible" title="日志详情" size="640px">
      <template v-if="current">
        <el-descriptions :column="1" border label-width="120px">
          <el-descriptions-item label="操作时间">{{ formatTime(current.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="操作人">
            {{ operatorLabel(current) }}（ID {{ current.operatorUserId ?? '-' }}）
          </el-descriptions-item>
          <el-descriptions-item label="操作类型">{{ current.operationType }}</el-descriptions-item>
          <el-descriptions-item label="业务动作">{{ current.action || '-' }}</el-descriptions-item>
          <el-descriptions-item label="目标">
            {{ current.targetType || '-' }} / {{ current.targetId ?? '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="结果">
            <el-tag :type="isFailed(current) ? 'danger' : 'success'">
              {{ isFailed(current) ? '失败' : '成功' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="耗时">{{ current.costMs ?? '-' }} ms</el-descriptions-item>
          <el-descriptions-item label="接口方法">{{ current.method || '-' }}</el-descriptions-item>
          <el-descriptions-item label="IP / UA">
            {{ current.ipAddress || '-' }}
            <div class="cell-hint">{{ current.userAgent || '-' }}</div>
          </el-descriptions-item>
          <el-descriptions-item label="TraceId">
            <div class="trace-row">
              <code>{{ current.traceId || '-' }}</code>
              <AppButton v-if="current.traceId" text type="primary" @click="copyTraceId(current.traceId)">
                复制
              </AppButton>
            </div>
          </el-descriptions-item>
          <el-descriptions-item v-if="current.errorMessage" label="异常">
            <span class="error-text">{{ current.errorMessage }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <h3 class="detail-title">detail_json 原文</h3>
        <pre class="detail-json">{{ detailPretty }}</pre>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.stat-grid {
  display: grid;
  gap: 14px;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  margin-bottom: 16px;
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
}

.stat-card--danger {
  border-color: #f6b3b3;
  background: #fff6f6;
}

.stat-card__label {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.stat-card__value {
  color: #182230;
  font-size: 26px;
  font-weight: 600;
  line-height: 1.2;
}

.stat-card__value small {
  font-size: 13px;
  font-weight: 400;
  color: var(--app-text-secondary);
}

.stat-card__hint {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.operator {
  display: flex;
  flex-direction: column;
}

.operator small,
.cell-hint {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.trace-row {
  display: flex;
  align-items: center;
  gap: 8px;
  word-break: break-all;
}

.detail-title {
  margin: 22px 0 10px;
  font-size: 15px;
  color: #182230;
}

.detail-json {
  max-height: 380px;
  padding: 14px;
  overflow: auto;
  border-radius: 8px;
  background: #f6f8fa;
  color: #1f2937;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}

.error-text {
  color: #c0392b;
}

:deep(.log-row--failed) {
  background: #fff8f8;
}
</style>
