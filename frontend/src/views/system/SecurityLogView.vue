<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  ElDatePicker,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElOption,
  ElPagination,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElTag
} from 'element-plus'

import { securityLogApi } from '@/api/audit'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import type { LoginLogRow, OperationLogRow, SecuritySummary } from '@/types/audit'

/**
 * 安全日志页面（成员2）。
 *
 * 定位是"管理员的安全事件审计"：和操作日志 / 登录日志同源同库，但视角不同——
 * 操作日志回答"谁做了什么"，安全日志回答"有没有异常"：
 * 登录失败集中在哪些原因、哪些 IP 在短时间内反复失败、哪些写操作在报错。
 *
 * 接口路径 /api/v1/auth/logs/* 与库里已存在的权限行
 * api.auth.login-log.page / api.auth.operation-log.page 对齐，
 * 只授给院系管理员，服务端还有一层角色校验兜底。
 */
const vLoading = ElLoading.directive

type LogTab = 'login' | 'operation'
const activeTab = ref<LogTab>('login')

const summaryLoading = ref(false)
const summary = ref<SecuritySummary>({
  todaySuccess: 0,
  todayFailed: 0,
  todayDistinctAccounts: 0,
  todayFailedOperations: 0,
  failureReasons: [],
  suspiciousIps: []
})

/** 失败原因枚举 → 中文文案（后端存的是 LoginFailureReason 枚举名） */
const failureReasonLabels: Record<string, string> = {
  CAPTCHA_INVALID: '验证码错误',
  ACCOUNT_LOCKED: '账号已锁定',
  INVALID_CREDENTIALS: '账号或密码错误',
  ACCOUNT_DISABLED: '账号已停用',
  EMAIL_NOT_VERIFIED: '邮箱未验证',
  ROLE_NOT_ASSIGNED: '未分配角色'
}

function reasonLabel(reason: string | null) {
  if (!reason) {
    return '未标注原因'
  }
  return failureReasonLabels[reason] || reason
}

// ---------------- 登录审计 ----------------

const loginLoading = ref(false)
const loginRows = ref<LoginLogRow[]>([])
const loginTotal = ref(0)
const loginQuery = reactive({
  page: 1,
  size: 10,
  result: '',
  failureReason: '',
  ipAddress: '',
  keyword: '',
  range: [] as string[]
})

async function loadLogin() {
  loginLoading.value = true
  try {
    const data = await securityLogApi.loginAudit({
      page: loginQuery.page,
      size: loginQuery.size,
      result: loginQuery.result || undefined,
      failureReason: loginQuery.failureReason || undefined,
      ipAddress: loginQuery.ipAddress || undefined,
      keyword: loginQuery.keyword || undefined,
      startTime: loginQuery.range?.[0] || undefined,
      endTime: loginQuery.range?.[1] || undefined
    })
    loginRows.value = data.records
    loginTotal.value = data.total
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '登录审计加载失败')
  } finally {
    loginLoading.value = false
  }
}

function searchLogin() {
  loginQuery.page = 1
  void loadLogin()
}

function resetLoginQuery() {
  loginQuery.page = 1
  loginQuery.result = ''
  loginQuery.failureReason = ''
  loginQuery.ipAddress = ''
  loginQuery.keyword = ''
  loginQuery.range = []
  void loadLogin()
}

// ---------------- 异常操作 ----------------

const operationLoading = ref(false)
const operationLoaded = ref(false)
const operationRows = ref<OperationLogRow[]>([])
const operationTotal = ref(0)
const operationQuery = reactive({
  page: 1,
  size: 10,
  keyword: '',
  range: [] as string[]
})

async function loadOperations() {
  operationLoading.value = true
  try {
    const data = await securityLogApi.failedOperations({
      page: operationQuery.page,
      size: operationQuery.size,
      keyword: operationQuery.keyword || undefined,
      startTime: operationQuery.range?.[0] || undefined,
      endTime: operationQuery.range?.[1] || undefined
    })
    operationRows.value = data.records
    operationTotal.value = data.total
    operationLoaded.value = true
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '异常操作加载失败')
  } finally {
    operationLoading.value = false
  }
}

function searchOperations() {
  operationQuery.page = 1
  void loadOperations()
}

function resetOperationQuery() {
  operationQuery.page = 1
  operationQuery.keyword = ''
  operationQuery.range = []
  void loadOperations()
}

// ---------------- 概览 ----------------

async function loadSummary() {
  summaryLoading.value = true
  try {
    summary.value = await securityLogApi.summary()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '安全概览加载失败')
  } finally {
    summaryLoading.value = false
  }
}

function refreshAll() {
  void loadSummary()
  if (activeTab.value === 'login') {
    void loadLogin()
  } else {
    void loadOperations()
  }
}

// ---------------- 展示辅助 ----------------

const reasonMax = computed(() =>
  summary.value.failureReasons.reduce((max, item) => Math.max(max, item.count), 0)
)

function reasonPercent(count: number) {
  if (!reasonMax.value) {
    return 0
  }
  return Math.max(6, Math.round((count / reasonMax.value) * 100))
}

function formatTime(value: string | null) {
  if (!value) {
    return '-'
  }
  return value.replace('T', ' ').slice(0, 19)
}

function loginAccountLabel(row: LoginLogRow) {
  if (row.realName || row.username) {
    return row.realName || row.username
  }
  return '未知账号'
}

function isFailed(row: LoginLogRow) {
  return row.result === 'FAILURE'
}

function failureReasonText(row: LoginLogRow) {
  if (!isFailed(row)) {
    return '-'
  }
  return reasonLabel(row.failureReason)
}

function rowClassName({ row }: { row: LoginLogRow }) {
  return isFailed(row) ? 'log-row--failed' : ''
}

function deviceLabel(userAgent: string | null) {
  if (!userAgent) {
    return '-'
  }
  if (userAgent.includes('Edg')) {
    return 'Edge'
  }
  if (userAgent.includes('Chrome')) {
    return 'Chrome'
  }
  if (userAgent.includes('Firefox')) {
    return 'Firefox'
  }
  if (userAgent.includes('Safari')) {
    return 'Safari'
  }
  return userAgent.slice(0, 24)
}

function useIpAsFilter(ip: string | null) {
  if (!ip) {
    return
  }
  activeTab.value = 'login'
  loginQuery.ipAddress = ip
  loginQuery.result = 'FAILURE'
  loginQuery.page = 1
  void loadLogin()
}

onMounted(() => {
  void loadSummary()
  void loadLogin()
})

/** 切到"异常操作"时才首次拉数据，进页面不多打一个接口 */
watch(activeTab, (tab) => {
  if (tab === 'operation' && !operationLoaded.value) {
    void loadOperations()
  }
})
</script>

<template>
  <div v-loading="summaryLoading" class="page-shell">
    <AppPageHeader
      title="安全日志"
      description="面向管理员的安全事件审计：登录失败原因、反复失败的来源 IP、以及报错的写操作。只读，日志不可改。"
    >
      <template #actions>
        <el-tag type="danger" effect="plain">仅院系管理员</el-tag>
        <AppButton @click="refreshAll">刷新</AppButton>
      </template>
    </AppPageHeader>

    <div class="stat-grid">
      <div class="stat-card">
        <span class="stat-card__label">今日登录成功</span>
        <strong class="stat-card__value">{{ summary.todaySuccess }}</strong>
        <span class="stat-card__hint">含所有角色</span>
      </div>
      <div class="stat-card" :class="{ 'stat-card--danger': summary.todayFailed > 0 }">
        <span class="stat-card__label">今日登录失败</span>
        <strong class="stat-card__value">{{ summary.todayFailed }}</strong>
        <span class="stat-card__hint">验证码错误、密码错误等</span>
      </div>
      <div class="stat-card">
        <span class="stat-card__label">今日涉及账号</span>
        <strong class="stat-card__value">{{ summary.todayDistinctAccounts }}</strong>
        <span class="stat-card__hint">成功与失败去重</span>
      </div>
      <div class="stat-card" :class="{ 'stat-card--danger': summary.todayFailedOperations > 0 }">
        <span class="stat-card__label">今日报错操作</span>
        <strong class="stat-card__value">{{ summary.todayFailedOperations }}</strong>
        <span class="stat-card__hint">写操作抛异常的次数</span>
      </div>
    </div>

    <div class="insight-grid">
      <section class="insight-card">
        <header class="insight-card__head">
          <h3>失败原因分布</h3>
          <small>今日</small>
        </header>
        <div v-if="summary.failureReasons.length" class="reason-list">
          <div v-for="item in summary.failureReasons" :key="item.reason || 'unknown'" class="reason-item">
            <div class="reason-item__head">
              <span>{{ reasonLabel(item.reason) }}</span>
              <strong>{{ item.count }}</strong>
            </div>
            <div class="reason-item__bar">
              <i :style="{ width: reasonPercent(item.count) + '%' }" />
            </div>
          </div>
        </div>
        <p v-else class="insight-card__empty">今天还没有失败的登录记录。</p>
      </section>

      <section class="insight-card">
        <header class="insight-card__head">
          <h3>可疑来源 IP</h3>
          <small>近 24 小时失败 ≥ 3 次</small>
        </header>
        <el-table
          v-if="summary.suspiciousIps.length"
          :data="summary.suspiciousIps"
          size="small"
          :show-header="true"
        >
          <el-table-column prop="ipAddress" label="IP" min-width="130" />
          <el-table-column label="失败次数" width="90" align="right">
            <template #default="{ row }">
              <el-tag type="danger" effect="plain">{{ row.failedCount }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="涉及账号" width="90" align="right">
            <template #default="{ row }">{{ row.accountCount }}</template>
          </el-table-column>
          <el-table-column label="操作" width="80" align="center">
            <template #default="{ row }">
              <AppButton text type="primary" @click="useIpAsFilter(row.ipAddress)">查明细</AppButton>
            </template>
          </el-table-column>
        </el-table>
        <p v-else class="insight-card__empty">没有短时间内反复失败的 IP，暂时正常。</p>
      </section>
    </div>

    <el-tabs v-model="activeTab" class="log-tabs">
      <el-tab-pane label="登录审计" name="login">
        <AppSearch :loading="loginLoading" label-width="76px" @search="searchLogin" @reset="resetLoginQuery">
          <el-form-item label="结果">
            <el-select v-model="loginQuery.result" clearable placeholder="全部" style="width: 110px">
              <el-option label="成功" value="SUCCESS" />
              <el-option label="失败" value="FAILURE" />
            </el-select>
          </el-form-item>
          <el-form-item label="失败原因">
            <el-select v-model="loginQuery.failureReason" clearable placeholder="全部" style="width: 150px">
              <el-option
                v-for="(label, code) in failureReasonLabels"
                :key="code"
                :label="label"
                :value="code"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="来源 IP">
            <el-input v-model="loginQuery.ipAddress" clearable placeholder="如 127.0" style="width: 130px" />
          </el-form-item>
          <el-form-item label="关键字">
            <el-input
              v-model="loginQuery.keyword"
              clearable
              placeholder="账号 / 姓名 / IP / UA"
              style="width: 220px"
            />
          </el-form-item>
          <el-form-item label="时间范围">
            <el-date-picker
              v-model="loginQuery.range"
              type="datetimerange"
              value-format="YYYY-MM-DD HH:mm:ss"
              range-separator="至"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              style="width: 340px"
            />
          </el-form-item>
        </AppSearch>

        <el-table
          v-loading="loginLoading"
          :data="loginRows"
          :row-class-name="rowClassName"
          empty-text="暂无登录记录"
        >
          <el-table-column label="时间" width="170">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="账号" min-width="140">
            <template #default="{ row }">
              <div class="operator">
                <span>{{ loginAccountLabel(row) }}</span>
                <small v-if="row.username && row.realName">{{ row.username }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="结果" width="86" align="center">
            <template #default="{ row }">
              <el-tag :type="isFailed(row) ? 'danger' : 'success'">
                {{ isFailed(row) ? '失败' : '成功' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="失败原因" min-width="140">
            <template #default="{ row }">
              <span :class="{ 'error-text': isFailed(row) }">{{ failureReasonText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="IP" width="130">
            <template #default="{ row }">
              <el-button v-if="row.ipAddress" link type="primary" @click="useIpAsFilter(row.ipAddress)">
                {{ row.ipAddress }}
              </el-button>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="设备" width="110">
            <template #default="{ row }">{{ deviceLabel(row.userAgent) }}</template>
          </el-table-column>
        </el-table>

        <div class="pagination">
          <el-pagination
            v-model:current-page="loginQuery.page"
            v-model:page-size="loginQuery.size"
            layout="total, sizes, prev, pager, next"
            :total="loginTotal"
            :page-sizes="[10, 20, 50, 100]"
            @change="loadLogin"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane label="异常操作" name="operation">
        <p class="tab-hint">
          这里只列写操作里失败的那部分：接口报错、参数校验不通过、权限不足等。
          成功操作的完整流水在「操作日志」页面。
        </p>

        <AppSearch
          :loading="operationLoading"
          label-width="76px"
          @search="searchOperations"
          @reset="resetOperationQuery"
        >
          <el-form-item label="关键字">
            <el-input
              v-model="operationQuery.keyword"
              clearable
              placeholder="操作类型 / 接口 / 错误信息 / IP / 操作人"
              style="width: 300px"
            />
          </el-form-item>
          <el-form-item label="时间范围">
            <el-date-picker
              v-model="operationQuery.range"
              type="datetimerange"
              value-format="YYYY-MM-DD HH:mm:ss"
              range-separator="至"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              style="width: 340px"
            />
          </el-form-item>
        </AppSearch>

        <el-table
          v-loading="operationLoading"
          :data="operationRows"
          empty-text="暂无失败的操作记录：说明最近的写操作都成功了"
        >
          <el-table-column label="时间" width="170">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作人" min-width="130">
            <template #default="{ row }">
              <div class="operator">
                <span>{{ row.operatorName || row.operatorUsername || '未知' }}</span>
                <small v-if="row.operatorUserId">#{{ row.operatorUserId }}</small>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="操作类型" min-width="180">
            <template #default="{ row }">
              <el-tag type="info" effect="plain">{{ row.operationType }}</el-tag>
              <div v-if="row.method" class="cell-hint">{{ row.method }}</div>
            </template>
          </el-table-column>
          <el-table-column label="错误信息" min-width="220">
            <template #default="{ row }">
              <span class="error-text">{{ row.errorMessage || row.description || '未记录错误信息' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="IP" width="130">
            <template #default="{ row }">{{ row.ipAddress || '-' }}</template>
          </el-table-column>
        </el-table>

        <div class="pagination">
          <el-pagination
            v-model:current-page="operationQuery.page"
            v-model:page-size="operationQuery.size"
            layout="total, sizes, prev, pager, next"
            :total="operationTotal"
            :page-sizes="[10, 20, 50, 100]"
            @change="loadOperations"
          />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.page-shell {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 12px;
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px 16px;
  background: #fff;
  border: 1px solid #e5eaf2;
  border-radius: 10px;
}

.stat-card--danger {
  border-color: #f6c6c6;
  background: #fff7f7;
}

.stat-card__label {
  color: #6b7280;
  font-size: 13px;
}

.stat-card__value {
  font-size: 26px;
  color: #1b3f66;
  line-height: 1.2;
}

.stat-card--danger .stat-card__value {
  color: #c0392b;
}

.stat-card__hint {
  color: #9099a8;
  font-size: 12px;
}

.insight-grid {
  display: grid;
  grid-template-columns: minmax(280px, 1fr) minmax(320px, 1.2fr);
  gap: 12px;
}

.insight-card {
  padding: 14px 16px;
  background: #fff;
  border: 1px solid #e5eaf2;
  border-radius: 10px;
}

.insight-card__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 10px;
}

.insight-card__head h3 {
  margin: 0;
  font-size: 15px;
  color: #1b3f66;
}

.insight-card__head small {
  color: #9099a8;
  font-size: 12px;
}

.insight-card__empty {
  margin: 0;
  color: #9099a8;
  font-size: 13px;
}

.reason-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.reason-item__head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: #4a5160;
  margin-bottom: 4px;
}

.reason-item__bar {
  height: 8px;
  background: #eef2f8;
  border-radius: 999px;
  overflow: hidden;
}

.reason-item__bar i {
  display: block;
  height: 100%;
  background: linear-gradient(90deg, #f0932b, #d64545);
  border-radius: 999px;
}

.log-tabs {
  background: #fff;
  border: 1px solid #e5eaf2;
  border-radius: 10px;
  padding: 4px 16px 16px;
}

.tab-hint {
  margin: 0 0 12px;
  color: #6b7280;
  font-size: 13px;
}

.operator {
  display: flex;
  flex-direction: column;
  line-height: 1.3;
}

.operator small {
  color: #9099a8;
  font-size: 11px;
}

.cell-hint {
  color: #9099a8;
  font-size: 12px;
}

.error-text {
  color: #c0392b;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

:deep(.log-row--failed) {
  background: #fff8f8;
}
</style>
