<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElAlert,
  ElButton,
  ElDescriptions,
  ElDescriptionsItem,
  ElDialog,
  ElDrawer,
  ElDropdown,
  ElDropdownItem,
  ElDropdownMenu,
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

import { dictionariesApi } from '@/api/dictionaries'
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
  AdminUserCreated,
  LoginLog,
  NonStudentUserPayload,
  OperationLog,
  PasswordResetResult,
  RoleSummary,
  UserDetail,
  UserInvitationResult,
  UserListItem,
  UserPageQuery,
  UserScopeOptions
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

const roleOptions = ref([
  { label: '学生', value: 'STUDENT' },
  { label: '辅导员', value: 'COUNSELOR' },
  { label: '企业 HR', value: 'HR' },
  { label: '院系管理员', value: 'COLLEGE_ADMIN' }
])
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
const canCreateUser = computed(() => authStore.hasPermission('api.user.create'))
const canInviteUser = computed(() => authStore.hasPermission('api.user.invite'))
const canAssignRoles = computed(() => authStore.hasPermission('api.user.role.assign'))
const canAssignScope = computed(() => authStore.hasPermission('api.user.data-scope.assign'))
const editTargetIsStudent = computed(
  () => selectedUser.value?.roles.some((role) => role.roleCode === 'STUDENT') ?? false
)

const provisionVisible = ref(false)
const provisionMode = ref<'create' | 'invite'>('create')
const provisionSaving = ref(false)
const provisionForm = reactive({
  username: '',
  realName: '',
  phone: '',
  email: '',
  roleCodes: [] as string[]
})
const provisionResult = ref<AdminUserCreated | UserInvitationResult | null>(null)
const provisionResultMode = ref<'create' | 'invite'>('create')
const provisionResultVisible = ref(false)
const createdProvision = computed(() =>
  provisionResult.value ? provisionResult.value as AdminUserCreated : null
)
const invitedProvision = computed(() =>
  provisionResult.value ? provisionResult.value as UserInvitationResult : null
)

const roleDialogVisible = ref(false)
const roleSaving = ref(false)
const roleTarget = ref<UserDetail | null>(null)
const roleForm = reactive({ roleCodes: [] as string[] })

const scopeDialogVisible = ref(false)
const scopeSaving = ref(false)
const scopeTarget = ref<UserDetail | null>(null)
const scopeOptions = ref<UserScopeOptions>({ classes: [], colleges: [], companies: [] })
const scopeForm = reactive({
  managedClassIds: [] as number[],
  managedCollegeIds: [] as number[],
  companyIds: [] as number[]
})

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

async function loadRuntimeRoleOptions() {
  try {
    const dictionary = await dictionariesApi.runtime('role_code')
    if (dictionary.items.length) {
      roleOptions.value = dictionary.items
        .filter((item) => item.status === 1)
        .map((item) => ({ label: item.itemLabel, value: item.itemValue }))
    }
  } catch {
    // 字典接口尚未初始化时保留内置固定角色，避免用户管理页不可用。
  }
}

function openProvision(mode: 'create' | 'invite') {
  provisionMode.value = mode
  Object.assign(provisionForm, {
    username: '',
    realName: '',
    phone: '',
    email: '',
    roleCodes: []
  })
  provisionVisible.value = true
}

async function submitProvision() {
  if (!provisionForm.username.trim() || !provisionForm.realName.trim()) {
    ElMessage.warning('请填写用户名和姓名')
    return
  }
  if (!provisionForm.roleCodes.length) {
    ElMessage.warning('请至少选择一个非学生角色')
    return
  }
  const payload: NonStudentUserPayload = {
    username: provisionForm.username.trim(),
    realName: provisionForm.realName.trim(),
    phone: provisionForm.phone.trim() || undefined,
    email: provisionForm.email.trim() || undefined,
    roleCodes: [...provisionForm.roleCodes]
  }
  provisionSaving.value = true
  try {
    provisionResult.value = provisionMode.value === 'create'
      ? await usersApi.create(payload)
      : await usersApi.invite(payload)
    provisionResultMode.value = provisionMode.value
    provisionVisible.value = false
    provisionResultVisible.value = true
    await loadPage()
  } finally {
    provisionSaving.value = false
  }
}

async function copyProvisionSecret() {
  if (!provisionResult.value) return
  const value = provisionResultMode.value === 'create'
    ? (provisionResult.value as AdminUserCreated).temporaryPassword
    : (provisionResult.value as UserInvitationResult).invitationToken
  try {
    await navigator.clipboard.writeText(value)
    ElMessage.success('凭据已复制')
  } catch {
    ElMessage.warning('浏览器未允许自动复制，请手动选择复制')
  }
}

function invitationLink(token: string): string {
  return `${window.location.origin}/accept-invitation?token=${encodeURIComponent(token)}`
}

async function openRoleDialog(userId: number) {
  roleTarget.value = await usersApi.detail(userId)
  roleForm.roleCodes = roleTarget.value.roles.map((role) => role.roleCode)
  roleDialogVisible.value = true
}

async function saveRoles() {
  if (!roleTarget.value) return
  if (!roleForm.roleCodes.length) {
    ElMessage.warning('至少保留一个角色')
    return
  }
  roleSaving.value = true
  try {
    const updated = await usersApi.assignRoles(roleTarget.value.userId, roleForm.roleCodes)
    roleTarget.value = updated
    roleDialogVisible.value = false
    ElMessage.success('用户角色已更新')
    await loadPage()
  } finally {
    roleSaving.value = false
  }
}

async function ensureScopeOptions() {
  if (!scopeOptions.value.classes.length
      && !scopeOptions.value.colleges.length
      && !scopeOptions.value.companies.length) {
    scopeOptions.value = await usersApi.scopeOptions()
  }
}

async function openScopeDialog(userId: number) {
  await ensureScopeOptions()
  scopeTarget.value = await usersApi.detail(userId)
  scopeForm.managedClassIds = [...scopeTarget.value.dataScope.managedClassIds]
  scopeForm.managedCollegeIds = [...scopeTarget.value.dataScope.managedCollegeIds]
  scopeForm.companyIds = [...scopeTarget.value.dataScope.companyIds]
  scopeDialogVisible.value = true
}

function targetHasRole(roleCode: string): boolean {
  return scopeTarget.value?.roles.some((role) => role.roleCode === roleCode) ?? false
}

async function saveScope() {
  if (!scopeTarget.value) return
  scopeSaving.value = true
  try {
    const updated = await usersApi.updateDataScope(scopeTarget.value.userId, {
      managedClassIds: scopeForm.managedClassIds,
      managedCollegeIds: scopeForm.managedCollegeIds,
      companyIds: scopeForm.companyIds
    })
    scopeTarget.value = updated
    scopeDialogVisible.value = false
    ElMessage.success('用户数据范围已更新')
    await loadPage()
  } finally {
    scopeSaving.value = false
  }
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

onMounted(() => {
  void Promise.all([loadPage(), loadRuntimeRoleOptions()])
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="用户管理"
      description="管理员可创建和邀请非学生账号、分配角色及数据范围；全部写操作由后端再次鉴权。"
    >
      <template #actions>
        <AppButton
          v-if="canCreateUser"
          type="primary"
          @click="openProvision('create')"
        >
          创建非学生用户
        </AppButton>
        <AppButton
          v-if="canInviteUser"
          type="success"
          plain
          @click="openProvision('invite')"
        >
          邀请非学生用户
        </AppButton>
      </template>
    </AppPageHeader>

    <AppSearch
      class="user-search"
      :label-width="56"
      :loading="loading"
      @search="loadPage"
      @reset="resetQuery"
    >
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
        <ElSelect v-model="query.roleCode" clearable>
          <ElOption
            v-for="role in roleOptions"
            :key="role.value"
            :label="role.label"
            :value="role.value"
          />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="状态">
        <ElSelect v-model="query.status" clearable>
          <ElOption label="启用" :value="1" />
          <ElOption label="停用" :value="0" />
        </ElSelect>
      </ElFormItem>
    </AppSearch>

    <div class="user-table-card">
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
            <AppButton
              text
              type="primary"
              size="small"
              @click="openDetail(Number(row.userId))"
            >
              详情
            </AppButton>
            <AppButton
              v-if="canEdit"
              text
              type="primary"
              size="small"
              @click="openEdit(Number(row.userId))"
            >
              编辑
            </AppButton>
            <ElDropdown
              v-if="canAssignRoles || canAssignScope || canChangeStatus || canResetPassword || canViewLogs"
              trigger="click"
              placement="bottom-end"
            >
              <AppButton text type="primary" size="small">更多</AppButton>
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem
                    v-if="canAssignRoles"
                    @click="openRoleDialog(Number(row.userId))"
                  >
                    分配角色
                  </ElDropdownItem>
                  <ElDropdownItem
                    v-if="canAssignScope"
                    @click="openScopeDialog(Number(row.userId))"
                  >
                    设置数据范围
                  </ElDropdownItem>
                  <ElDropdownItem
                    v-if="canChangeStatus"
                    @click="changeStatus(row as unknown as UserListItem)"
                  >
                    {{ Number(row.status) === 1 ? '停用账号' : '启用账号' }}
                  </ElDropdownItem>
                  <ElDropdownItem
                    v-if="canViewLogs"
                    @click="openLogs(row as unknown as UserListItem)"
                  >
                    安全日志
                  </ElDropdownItem>
                  <ElDropdownItem
                    v-if="canResetPassword"
                    divided
                    :disabled="resetLoadingUserId === Number(row.userId)"
                    @click="resetPassword(row as unknown as UserListItem)"
                  >
                    {{ resetLoadingUserId === Number(row.userId) ? '正在重置...' : '重置密码' }}
                  </ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>
        </template>
      </AppTable>
    </div>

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

    <ElDialog
      v-model="provisionVisible"
      :title="provisionMode === 'create' ? '创建非学生用户' : '邀请非学生用户'"
      width="620px"
      :close-on-click-modal="false"
    >
      <ElAlert
        :title="provisionMode === 'create' ? '直接启用账号' : '邀请后由用户设置密码'"
        :description="provisionMode === 'create'
          ? '保存后生成一次性临时密码，用户首次登录必须修改。'
          : '保存后生成 72 小时有效的邀请令牌，用户接受邀请后账号才启用。'"
        type="info"
        :closable="false"
        show-icon
        class="dialog-hint"
      />
      <el-form label-position="top">
        <div class="dialog-grid">
          <ElFormItem label="用户名" required>
            <ElInput v-model="provisionForm.username" maxlength="50" placeholder="4-50 位字母、数字或下划线" />
          </ElFormItem>
          <ElFormItem label="姓名" required>
            <ElInput v-model="provisionForm.realName" maxlength="50" />
          </ElFormItem>
          <ElFormItem label="手机号">
            <ElInput v-model="provisionForm.phone" maxlength="20" />
          </ElFormItem>
          <ElFormItem label="邮箱">
            <ElInput v-model="provisionForm.email" maxlength="100" />
          </ElFormItem>
        </div>
        <ElFormItem label="角色" required>
          <ElSelect v-model="provisionForm.roleCodes" multiple style="width: 100%">
            <ElOption
              v-for="role in roleOptions.filter((item) => item.value !== 'STUDENT')"
              :key="role.value"
              :label="role.label"
              :value="role.value"
            />
          </ElSelect>
        </ElFormItem>
      </el-form>
      <div class="dialog-actions">
        <AppButton @click="provisionVisible = false">取消</AppButton>
        <AppButton type="primary" :loading="provisionSaving" @click="submitProvision">
          {{ provisionMode === 'create' ? '创建账号' : '生成邀请' }}
        </AppButton>
      </div>
    </ElDialog>

    <ElDialog
      v-model="provisionResultVisible"
      :title="provisionResultMode === 'create' ? '账号创建成功' : '邀请创建成功'"
      width="620px"
      :close-on-click-modal="false"
    >
      <ElAlert
        title="敏感凭据仅显示一次"
        description="请通过安全方式交给用户，关闭窗口后不能再次查看。"
        type="warning"
        :closable="false"
        show-icon
      />
      <template v-if="provisionResult">
        <p class="dialog-hint">
          用户名：{{ provisionResult.username }}；角色：{{ provisionResult.roleCodes.join('、') }}
        </p>
        <template v-if="provisionResultMode === 'create'">
          <p class="dialog-hint">临时密码：</p>
          <ElInput
            :model-value="createdProvision?.temporaryPassword ?? ''"
            readonly
          />
        </template>
        <template v-else>
          <p class="dialog-hint">邀请令牌（有效期至 {{ invitedProvision?.expiresAt }}）：</p>
          <ElInput
            :model-value="invitedProvision?.invitationToken ?? ''"
            type="textarea"
            :rows="3"
            readonly
          />
          <p class="dialog-hint">
            接受地址：{{ invitationLink(invitedProvision?.invitationToken ?? '') }}
          </p>
        </template>
        <div class="dialog-actions result-actions">
          <AppButton type="primary" @click="copyProvisionSecret">复制凭据</AppButton>
          <AppButton @click="provisionResultVisible = false">我已记录</AppButton>
        </div>
      </template>
    </ElDialog>

    <ElDialog
      v-model="roleDialogVisible"
      :title="`分配用户角色 - ${roleTarget?.realName || roleTarget?.username || ''}`"
      width="520px"
    >
      <ElAlert
        title="固定四种角色"
        description="不能新建第五种角色；至少保留一个角色，且不能修改自己的角色。"
        type="info"
        :closable="false"
        show-icon
      />
      <ElFormItem label="角色" class="dialog-field">
        <ElSelect v-model="roleForm.roleCodes" multiple style="width: 100%">
          <ElOption
            v-for="role in roleOptions"
            :key="role.value"
            :label="role.label"
            :value="role.value"
          />
        </ElSelect>
      </ElFormItem>
      <div class="dialog-actions">
        <AppButton @click="roleDialogVisible = false">取消</AppButton>
        <AppButton type="primary" :loading="roleSaving" @click="saveRoles">保存角色</AppButton>
      </div>
    </ElDialog>

    <ElDialog
      v-model="scopeDialogVisible"
      :title="`设置数据范围 - ${scopeTarget?.realName || scopeTarget?.username || ''}`"
      width="680px"
    >
      <ElAlert
        title="数据范围由角色决定"
        description="辅导员配置管理班级，HR 配置所属企业，院系管理员配置授权院系；学生只允许访问本人。"
        type="info"
        :closable="false"
        show-icon
      />
      <ElFormItem label="管理班级（辅导员）" class="dialog-field">
        <ElSelect
          v-model="scopeForm.managedClassIds"
          multiple
          filterable
          :disabled="!targetHasRole('COUNSELOR')"
          style="width: 100%"
        >
          <ElOption v-for="item in scopeOptions.classes" :key="item.id" :label="item.name" :value="item.id" />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="授权院系（院系管理员）" class="dialog-field">
        <ElSelect
          v-model="scopeForm.managedCollegeIds"
          multiple
          filterable
          :disabled="!targetHasRole('COLLEGE_ADMIN')"
          style="width: 100%"
        >
          <ElOption v-for="item in scopeOptions.colleges" :key="item.id" :label="item.name" :value="item.id" />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="所属企业（企业 HR）" class="dialog-field">
        <ElSelect
          v-model="scopeForm.companyIds"
          multiple
          filterable
          :disabled="!targetHasRole('HR')"
          style="width: 100%"
        >
          <ElOption v-for="item in scopeOptions.companies" :key="item.id" :label="item.name" :value="item.id" />
        </ElSelect>
      </ElFormItem>
      <div class="dialog-actions">
        <AppButton @click="scopeDialogVisible = false">取消</AppButton>
        <AppButton type="primary" :loading="scopeSaving" @click="saveScope">保存范围</AppButton>
      </div>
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
.user-search {
  padding: 18px 18px 4px;
  margin-bottom: 18px;
}

.user-search :deep(.el-form-item) {
  margin-right: 18px;
  margin-bottom: 14px;
}

.user-search :deep(.el-form-item__label) {
  color: #475467;
  font-weight: 500;
}

.user-search :deep(.el-input),
.user-search :deep(.el-select) {
  width: 160px;
}

.user-search :deep(.el-form-item:last-child) {
  margin-right: 0;
}

.user-table-card {
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 2px 8px rgb(16 24 40 / 3%);
}

.user-table-card :deep(.el-table__header-wrapper th.el-table__cell) {
  height: 46px;
  color: #344054;
  font-weight: 600;
  background: #f8fafc;
}

.user-table-card :deep(.el-table__body td.el-table__cell) {
  padding: 12px 0;
}

.user-table-card :deep(.app-table__pagination) {
  padding: 16px 18px 18px;
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
}

.row-actions {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  white-space: nowrap;
}

.row-actions :deep(.el-button) {
  padding: 4px;
  margin-left: 0;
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

.result-actions {
  margin-top: 16px;
}

.dialog-field {
  margin-top: 18px;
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
