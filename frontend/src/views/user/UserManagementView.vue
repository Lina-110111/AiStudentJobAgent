<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElDrawer,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTabPane,
  ElTable,
  ElTableColumn,
  ElTabs,
  ElTag,
  type FormRules
} from 'element-plus'

import { usersApi } from '@/api/users'
import AppButton from '@/components/common/AppButton.vue'
import AppForm from '@/components/common/AppForm.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import AppTable, {
  type AppTableColumn
} from '@/components/common/AppTable.vue'
import { useAuthStore } from '@/stores/auth'
import type {
  AdminUserUpdatePayload,
  LoginLog,
  OperationLog,
  PasswordResetResult,
  RoleSummary,
  UserDetail,
  UserListItem,
  UserPageQuery
} from '@/types/user'

interface EditForm {
  realName: string
  phone: string
  studentNo: string
  classId: number | undefined
  education: string
  graduationYear: number | undefined
  skills: string
  jobIntention: string
}

const authStore = useAuthStore()
const loading = ref(false)
const users = ref<UserListItem[]>([])
const total = ref(0)
const query = reactive<UserPageQuery>({
  page: 1,
  size: 10,
  username: '',
  realName: '',
  email: '',
  phone: '',
  roleCode: '',
  status: undefined
})

const roleOptions = [
  { label: '学生', value: 'STUDENT' },
  { label: '辅导员', value: 'COUNSELOR' },
  { label: '企业 HR', value: 'HR' },
  { label: '院系管理员', value: 'COLLEGE_ADMIN' }
]
const statusOptions = {
  1: { label: '启用', type: 'success' as const },
  0: { label: '停用', type: 'danger' as const }
}
const columns: AppTableColumn[] = [
  { prop: 'userId', label: 'ID', width: 80 },
  { prop: 'username', label: '用户名', minWidth: 120 },
  { prop: 'realName', label: '姓名', minWidth: 110 },
  { prop: 'phone', label: '手机号', minWidth: 130 },
  { prop: 'email', label: '邮箱', minWidth: 190 },
  { prop: 'roles', label: '角色', minWidth: 180 },
  { prop: 'status', label: '状态', width: 90 },
  { prop: 'createdAt', label: '创建时间', minWidth: 165 }
]
const tableData = computed(
  () => users.value as unknown as Record<string, unknown>[]
)

const detailVisible = ref(false)
const detailLoading = ref(false)
const selectedUser = ref<UserDetail | null>(null)

const editVisible = ref(false)
const editSaving = ref(false)
const editFormRef = ref<InstanceType<typeof AppForm>>()
const editForm = reactive<EditForm>(emptyEditForm())
const editFormModel = editForm as unknown as Record<string, unknown>
const editRules: FormRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
}

const resetDialogVisible = ref(false)
const resetLoadingUserId = ref<number | null>(null)
const resetResult = ref<PasswordResetResult | null>(null)

const logVisible = ref(false)
const logActiveTab = ref('login')
const logUser = ref<UserListItem | null>(null)
const loginLogLoading = ref(false)
const operationLogLoading = ref(false)
const loginLogs = ref<LoginLog[]>([])
const operationLogs = ref<OperationLog[]>([])
const loginTotal = ref(0)
const operationTotal = ref(0)
const loginPage = ref(1)
const operationPage = ref(1)
const logPageSize = ref(10)
const loginColumns: AppTableColumn[] = [
  { prop: 'result', label: '结果', width: 90 },
  { prop: 'failureReason', label: '失败原因', minWidth: 130 },
  { prop: 'ipAddress', label: 'IP', minWidth: 130 },
  { prop: 'userAgent', label: 'User-Agent', minWidth: 220 },
  { prop: 'createdAt', label: '时间', minWidth: 165 }
]
const operationColumns: AppTableColumn[] = [
  { prop: 'operationType', label: '操作类型', minWidth: 160 },
  { prop: 'operatorUserId', label: '操作人 ID', width: 100 },
  { prop: 'targetType', label: '目标类型', minWidth: 130 },
  { prop: 'targetId', label: '目标 ID', width: 90 },
  {
    prop: 'detailJson',
    label: '变更摘要',
    minWidth: 260,
    formatter: (_row, value) => {
      const text = String(value ?? '-')
      return text.length > 90 ? `${text.slice(0, 90)}...` : text
    }
  },
  { prop: 'createdAt', label: '时间', minWidth: 165 }
]
const loginLogData = computed(
  () => loginLogs.value as unknown as Record<string, unknown>[]
)
const operationLogData = computed(
  () => operationLogs.value as unknown as Record<string, unknown>[]
)

const canEdit = computed(() => authStore.hasPermission('button.user.update'))
const canChangeStatus = computed(() =>
  authStore.hasPermission('button.user.status')
)
const canResetPassword = computed(() =>
  authStore.hasPermission('button.user.reset-password')
)
const canViewLogs = computed(() => authStore.hasPermission('button.user.logs'))
const editTargetIsStudent = computed(
  () => selectedUser.value?.roles.some((role) => role.roleCode === 'STUDENT') ?? false
)

async function loadPage() {
  loading.value = true
  try {
    const result = await usersApi.page({
      ...query,
      username: query.username?.trim() || undefined,
      realName: query.realName?.trim() || undefined,
      email: query.email?.trim() || undefined,
      phone: query.phone?.trim() || undefined,
      roleCode: query.roleCode || undefined
    })
    users.value = result.records
    total.value = result.total
    query.page = result.page
    query.size = result.size
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  Object.assign(query, {
    page: 1,
    size: 10,
    username: '',
    realName: '',
    email: '',
    phone: '',
    roleCode: '',
    status: undefined
  })
  void loadPage()
}

async function openDetail(userId: number) {
  detailVisible.value = true
  detailLoading.value = true
  selectedUser.value = null
  try {
    selectedUser.value = await usersApi.detail(userId)
  } finally {
    detailLoading.value = false
  }
}

async function openEdit(userId: number) {
  if (!selectedUser.value || selectedUser.value.userId !== userId) {
    selectedUser.value = await usersApi.detail(userId)
  }
  const user = selectedUser.value
  if (!user) {
    return
  }
  Object.assign(editForm, {
    realName: user.realName ?? '',
    phone: user.phone ?? '',
    studentNo: user.studentProfile?.studentNo ?? '',
    classId: user.studentProfile?.classId ?? undefined,
    education: user.studentProfile?.education ?? '',
    graduationYear: user.studentProfile?.graduationYear ?? undefined,
    skills: user.studentProfile?.skills ?? '',
    jobIntention: user.studentProfile?.jobIntention ?? ''
  })
  editVisible.value = true
}

async function saveEdit() {
  if (!selectedUser.value) {
    return
  }
  try {
    await editFormRef.value?.validate()
  } catch {
    return
  }
  const payload: AdminUserUpdatePayload = {
    realName: editForm.realName.trim(),
    phone: editForm.phone.trim() || undefined
  }
  if (editTargetIsStudent.value) {
    payload.studentNo = editForm.studentNo.trim()
    payload.classId = editForm.classId
    payload.education = editForm.education.trim() || undefined
    payload.graduationYear = editForm.graduationYear ?? undefined
    payload.skills = editForm.skills.trim() || undefined
    payload.jobIntention = editForm.jobIntention.trim() || undefined
  }
  editSaving.value = true
  try {
    selectedUser.value = await usersApi.update(
      selectedUser.value.userId,
      payload
    )
    editVisible.value = false
    ElMessage.success('用户资料已更新')
    await loadPage()
  } finally {
    editSaving.value = false
  }
}

async function changeStatus(user: UserListItem) {
  const nextStatus = user.status === 1 ? 0 : 1
  const action = nextStatus === 1 ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(
      `确定${action}用户“${user.realName || user.username}”吗？`,
      `${action}用户`,
      { type: nextStatus === 0 ? 'warning' : 'info' }
    )
  } catch {
    return
  }
  await usersApi.updateStatus(user.userId, nextStatus)
  ElMessage.success(`用户已${action}`)
  await loadPage()
}

async function resetPassword(user: UserListItem) {
  try {
    await ElMessageBox.confirm(
      `重置后该用户全部会话将失效，并需要使用临时密码重新登录。确定重置“${user.realName || user.username}”的密码吗？`,
      '管理员重置密码',
      { type: 'warning', confirmButtonText: '确认重置' }
    )
  } catch {
    return
  }
  resetLoadingUserId.value = user.userId
  try {
    resetResult.value = await usersApi.resetPassword(user.userId)
    resetDialogVisible.value = true
  } finally {
    resetLoadingUserId.value = null
  }
}

async function copyTemporaryPassword() {
  if (!resetResult.value?.temporaryPassword) {
    return
  }
  try {
    await navigator.clipboard.writeText(resetResult.value.temporaryPassword)
    ElMessage.success('临时密码已复制')
  } catch {
    ElMessage.warning('浏览器未允许自动复制，请手动选择复制')
  }
}

function clearResetResult() {
  resetResult.value = null
}

async function openLogs(user: UserListItem) {
  logUser.value = user
  logVisible.value = true
  logActiveTab.value = 'login'
  loginPage.value = 1
  operationPage.value = 1
  await loadLoginLogs()
}

async function loadLoginLogs() {
  if (!logUser.value) {
    return
  }
  loginLogLoading.value = true
  try {
    const result = await usersApi.loginLogs(
      logUser.value.userId,
      loginPage.value,
      logPageSize.value
    )
    loginLogs.value = result.records
    loginTotal.value = result.total
    loginPage.value = result.page
    logPageSize.value = result.size
  } finally {
    loginLogLoading.value = false
  }
}

async function loadOperationLogs() {
  if (!logUser.value) {
    return
  }
  operationLogLoading.value = true
  try {
    const result = await usersApi.operationLogs(
      logUser.value.userId,
      operationPage.value,
      logPageSize.value
    )
    operationLogs.value = result.records
    operationTotal.value = result.total
    operationPage.value = result.page
    logPageSize.value = result.size
  } finally {
    operationLogLoading.value = false
  }
}

function changeLogTab(name: string | number) {
  if (name === 'operation') {
    void loadOperationLogs()
  } else {
    void loadLoginLogs()
  }
}

function rolesOf(row: Record<string, unknown>): RoleSummary[] {
  return (row.roles as RoleSummary[] | undefined) ?? []
}

function formatIds(values: number[] | undefined): string {
  return values?.length ? values.join('、') : '无'
}

function emptyEditForm(): EditForm {
  return {
    realName: '',
    phone: '',
    studentNo: '',
    classId: undefined,
    education: '',
    graduationYear: undefined,
    skills: '',
    jobIntention: ''
  }
}

onMounted(loadPage)
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="用户管理"
      description="管理员和辅导员仅能查看服务端授权范围内的用户；写操作会再次由后端鉴权。"
    />

    <AppSearch :loading="loading" @search="loadPage" @reset="resetQuery">
      <ElFormItem label="用户名">
        <ElInput v-model="query.username" clearable />
      </ElFormItem>
      <ElFormItem label="姓名">
        <ElInput v-model="query.realName" clearable />
      </ElFormItem>
      <ElFormItem label="邮箱">
        <ElInput v-model="query.email" clearable />
      </ElFormItem>
      <ElFormItem label="手机号">
        <ElInput v-model="query.phone" clearable />
      </ElFormItem>
      <ElFormItem label="角色">
        <ElSelect v-model="query.roleCode" clearable style="width: 150px">
          <ElOption
            v-for="role in roleOptions"
            :key="role.value"
            :label="role.label"
            :value="role.value"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="状态">
        <ElSelect v-model="query.status" clearable style="width: 110px">
          <ElOption label="启用" :value="1" />
          <ElOption label="停用" :value="0" />
        </ElSelect>
      </ElFormItem>
    </AppSearch>

    <AppTable
      :columns="columns"
      :data="tableData"
      :loading="loading"
      show-pagination
      :total="total"
      :page="query.page"
      :size="query.size"
      @page-change="(page, size) => { query.page = page; query.size = size; loadPage() }"
    >
      <template #cell-roles="{ row }">
        <div class="tag-list">
          <ElTag
            v-for="role in rolesOf(row)"
            :key="role.roleId"
            type="success"
            size="small"
          >
            {{ role.roleName }}
          </ElTag>
        </div>
      </template>
      <template #cell-status="{ value }">
        <AppStatusTag :status="String(value)" :options="statusOptions" />
      </template>
      <template #actions="{ row }">
        <div class="row-actions">
          <AppButton text type="primary" @click="openDetail(Number(row.userId))">
            详情
          </AppButton>
          <AppButton
            v-if="canEdit"
            text
            type="primary"
            @click="openEdit(Number(row.userId))"
          >
            编辑
          </AppButton>
          <AppButton
            v-if="canChangeStatus"
            text
            :type="Number(row.status) === 1 ? 'warning' : 'success'"
            @click="changeStatus(row as unknown as UserListItem)"
          >
            {{ Number(row.status) === 1 ? '停用' : '启用' }}
          </AppButton>
          <AppButton
            v-if="canResetPassword"
            text
            type="danger"
            :loading="resetLoadingUserId === Number(row.userId)"
            @click="resetPassword(row as unknown as UserListItem)"
          >
            重置密码
          </AppButton>
          <AppButton
            v-if="canViewLogs"
            text
            type="primary"
            @click="openLogs(row as unknown as UserListItem)"
          >
            日志
          </AppButton>
        </div>
      </template>
    </AppTable>

    <ElDrawer v-model="detailVisible" title="用户详情" size="620px">
      <div v-loading="detailLoading">
        <template v-if="selectedUser">
          <ElDescriptions :column="1" border>
            <ElDescriptionsItem label="用户名">{{ selectedUser.username }}</ElDescriptionsItem>
            <ElDescriptionsItem label="姓名">{{ selectedUser.realName }}</ElDescriptionsItem>
            <ElDescriptionsItem label="手机号">{{ selectedUser.phone || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="邮箱">{{ selectedUser.email || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="邮箱验证">
              {{ selectedUser.emailVerifiedAt ? '已验证' : '未验证' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="账号状态">
              <AppStatusTag :status="String(selectedUser.status)" :options="statusOptions" />
            </ElDescriptionsItem>
            <ElDescriptionsItem label="角色">
              <div class="tag-list">
                <ElTag
                  v-for="role in selectedUser.roles"
                  :key="role.roleId"
                  type="success"
                >
                  {{ role.roleName }}
                </ElTag>
              </div>
            </ElDescriptionsItem>
            <ElDescriptionsItem v-if="selectedUser.studentProfile" label="学号">
              {{ selectedUser.studentProfile.studentNo }}
            </ElDescriptionsItem>
            <ElDescriptionsItem v-if="selectedUser.studentProfile" label="班级 ID">
              {{ selectedUser.studentProfile.classId }}
            </ElDescriptionsItem>
            <ElDescriptionsItem v-if="selectedUser.studentProfile" label="学历">
              {{ selectedUser.studentProfile.education || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem v-if="selectedUser.studentProfile" label="技能">
              {{ selectedUser.studentProfile.skills || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem v-if="selectedUser.studentProfile" label="求职意向">
              {{ selectedUser.studentProfile.jobIntention || '-' }}
            </ElDescriptionsItem>
          </ElDescriptions>

          <h3 class="section-title">数据范围</h3>
          <ElDescriptions :column="1" border>
            <ElDescriptionsItem label="学生班级">
              {{ selectedUser.dataScope.studentClassId ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="学生院系">
              {{ selectedUser.dataScope.studentCollegeId ?? '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="管理班级">
              {{ formatIds(selectedUser.dataScope.managedClassIds) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="授权院系">
              {{ formatIds(selectedUser.dataScope.managedCollegeIds) }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="所属企业">
              {{ formatIds(selectedUser.dataScope.companyIds) }}
            </ElDescriptionsItem>
          </ElDescriptions>
        </template>
      </div>
    </ElDrawer>

    <ElDialog
      v-model="editVisible"
      title="编辑用户资料"
      width="620px"
      destroy-on-close
      :close-on-click-modal="false"
    >
      <AppForm
        ref="editFormRef"
        :model="editFormModel"
        :rules="editRules"
        label-position="top"
        @submit="saveEdit"
      >
        <div class="dialog-grid">
          <ElFormItem label="姓名" prop="realName">
            <ElInput v-model="editForm.realName" />
          </ElFormItem>
          <ElFormItem label="手机号">
            <ElInput v-model="editForm.phone" />
          </ElFormItem>
        </div>
        <template v-if="editTargetIsStudent">
          <div class="dialog-grid">
            <ElFormItem label="学号">
              <ElInput v-model="editForm.studentNo" />
            </ElFormItem>
            <ElFormItem label="班级 ID">
              <ElInputNumber
                v-model="editForm.classId"
                :min="1"
                :controls="false"
                style="width: 100%"
              />
            </ElFormItem>
          </div>
          <div class="dialog-grid">
            <ElFormItem label="学历">
              <ElInput v-model="editForm.education" />
            </ElFormItem>
            <ElFormItem label="毕业年份">
              <ElInputNumber
                v-model="editForm.graduationYear"
                :min="2000"
                :max="2100"
                :controls="false"
                style="width: 100%"
              />
            </ElFormItem>
          </div>
          <ElFormItem label="技能说明">
            <ElInput v-model="editForm.skills" type="textarea" :rows="3" />
          </ElFormItem>
          <ElFormItem label="求职意向">
            <ElInput v-model="editForm.jobIntention" type="textarea" :rows="3" />
          </ElFormItem>
        </template>
        <div class="dialog-actions">
          <AppButton @click="editVisible = false">取消</AppButton>
          <AppButton
            type="primary"
            native-type="submit"
            :loading="editSaving"
          >
            保存
          </AppButton>
        </div>
      </AppForm>
    </ElDialog>

    <ElDialog
      v-model="resetDialogVisible"
      title="密码已重置"
      width="500px"
      :close-on-click-modal="false"
      @closed="clearResetResult"
    >
      <ElAlert
        title="临时密码只显示一次"
        description="请通过安全方式交给用户。关闭窗口后无法再次查看。"
        type="warning"
        :closable="false"
        show-icon
      />
      <div v-if="resetResult" class="temp-password">
        <ElInput
          :model-value="resetResult.temporaryPassword"
          readonly
        />
        <AppButton type="primary" @click="copyTemporaryPassword">
          复制
        </AppButton>
      </div>
      <p v-if="resetResult" class="dialog-hint">
        已吊销 {{ resetResult.revokedSessionCount }} 个有效会话，用户下次登录必须修改密码。
      </p>
      <template #footer>
        <AppButton type="primary" @click="resetDialogVisible = false">
          我已记录
        </AppButton>
      </template>
    </ElDialog>

    <ElDrawer v-model="logVisible" title="用户安全记录" size="760px">
      <p class="drawer-description">
        用户：{{ logUser?.realName || logUser?.username }}
      </p>
      <ElTabs v-model="logActiveTab" @tab-change="changeLogTab">
        <ElTabPane label="登录记录" name="login">
          <AppTable
            :columns="loginColumns"
            :data="loginLogData"
            :loading="loginLogLoading"
            show-pagination
            :total="loginTotal"
            :page="loginPage"
            :size="logPageSize"
            @page-change="(page, size) => { loginPage = page; logPageSize = size; loadLoginLogs() }"
          >
            <template #cell-result="{ value }">
              <ElTag :type="value === 'SUCCESS' ? 'success' : 'danger'" size="small">
                {{ value === 'SUCCESS' ? '成功' : '失败' }}
              </ElTag>
            </template>
          </AppTable>
        </ElTabPane>
        <ElTabPane label="操作记录" name="operation">
          <AppTable
            :columns="operationColumns"
            :data="operationLogData"
            :loading="operationLogLoading"
            show-pagination
            :total="operationTotal"
            :page="operationPage"
            :size="logPageSize"
            @page-change="(page, size) => { operationPage = page; logPageSize = size; loadOperationLogs() }"
          />
        </ElTabPane>
      </ElTabs>
    </ElDrawer>
  </div>
</template>

<style scoped>
.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 2px;
}

.section-title {
  margin: 24px 0 12px;
  color: #182230;
  font-size: 16px;
}

.dialog-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.temp-password {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  margin-top: 18px;
}

.dialog-hint,
.drawer-description {
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

@media (max-width: 760px) {
  .dialog-grid {
    grid-template-columns: 1fr;
  }
}
</style>
