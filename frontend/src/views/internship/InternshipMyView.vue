<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAlert,
  ElDatePicker,
  ElForm,
  ElFormItem,
  ElInput,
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

import { internshipApi } from '@/api/internship'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppStatusTag from '@/components/common/AppStatusTag.vue'
import { useAuthStore } from '@/stores/auth'
import {
  INTERNSHIP_STATUS_OPTIONS,
  type InternshipApplyPayload,
  type InternshipListItem,
  type InternshipStatus
} from '@/types/internship'

const router = useRouter()
const authStore = useAuthStore()

const vLoading = ElLoading.directive

const canView = computed(() => authStore.hasPermission('page.internship.my'))
const canCreate = computed(() => authStore.hasPermission('api.internship.create'))
const canEdit = computed(() => authStore.hasPermission('api.internship.update'))
const canResubmit = computed(() => authStore.hasPermission('api.internship.resubmit'))
const canDetail = computed(() => authStore.hasPermission('page.internship.detail'))

interface ApplyFormState {
  companyName: string
  positionName: string
  mentorName: string
  startDate: string
  endDate: string
  description: string
}

const loading = ref(false)
const rows = ref<InternshipListItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ status: '', keyword: '' })

const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<ApplyFormState>(emptyForm())

const rules: FormRules = {
  companyName: [{ required: true, message: '请输入实习企业名称', trigger: 'blur' }],
  positionName: [{ required: true, message: '请输入实习岗位名称', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }]
}

function emptyForm(): ApplyFormState {
  return {
    companyName: '',
    positionName: '',
    mentorName: '',
    startDate: '',
    endDate: '',
    description: ''
  }
}

function buildPayload(): InternshipApplyPayload {
  return {
    companyName: form.companyName.trim(),
    positionName: form.positionName.trim(),
    mentorName: form.mentorName.trim() || null,
    mentorId: null,
    counselorId: null,
    startDate: form.startDate,
    endDate: form.endDate,
    description: form.description.trim() || null
  }
}

async function loadRows() {
  loading.value = true
  try {
    const result = await internshipApi.page({
      status: query.status || undefined,
      keyword: query.keyword || undefined,
      onlyMine: true,
      page: page.value,
      size: size.value
    })
    rows.value = result.records
    total.value = result.total
  } catch {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  void loadRows()
}

function handleReset() {
  query.status = ''
  query.keyword = ''
  page.value = 1
  void loadRows()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  void loadRows()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

function openEdit(row: InternshipListItem) {
  editingId.value = row.id
  Object.assign(form, {
    companyName: row.companyName,
    positionName: row.positionName,
    mentorName: '',
    startDate: row.startDate ?? '',
    endDate: row.endDate ?? '',
    description: ''
  })
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

async function submitForm() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) {
    return
  }
  if (form.startDate && form.endDate && form.startDate > form.endDate) {
    ElMessage.warning('开始日期不能晚于结束日期')
    return
  }
  saving.value = true
  try {
    if (editingId.value === null) {
      await internshipApi.create(buildPayload())
      ElMessage.success('实习申请已提交，进入企业导师审批')
    } else {
      await internshipApi.update(editingId.value, buildPayload())
      ElMessage.success('实习申请已更新')
    }
    dialogVisible.value = false
    void loadRows()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
  }
}

async function resubmit(row: InternshipListItem) {
  try {
    await ElMessageBox.confirm(
      `确认重新提交「${row.companyName} · ${row.positionName}」吗？提交后回到被退回的审批节点。`,
      '重新提交',
      { type: 'info', confirmButtonText: '重新提交', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await internshipApi.resubmit(row.id)
    ElMessage.success('已重新提交')
    void loadRows()
  } catch {
    // 错误提示由请求拦截器统一处理
  }
}

function openDetail(row: InternshipListItem) {
  void router.push({ name: 'internship-detail', params: { id: row.id } })
}

function canEditRow(row: InternshipListItem) {
  return canEdit.value && (row.status === 'RETURNED' || row.status === 'PENDING')
}

const canUsePage = computed(() => canView.value)

onMounted(() => {
  if (canUsePage.value) {
    void loadRows()
  }
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="我的实习"
      description="提交实习申请并跟踪三级审批进度：企业导师 → 辅导员 → 院系管理员。被退回后可修改内容再次提交。"
    >
      <template #actions>
        <AppButton v-if="canCreate" type="primary" @click="openCreate">新建实习申请</AppButton>
      </template>
    </AppPageHeader>

    <el-alert
      v-if="!canUsePage"
      title="当前账号没有「我的实习」页面权限，学生账号可在此提交实习申请。"
      type="warning"
      :closable="false"
      show-icon
      class="role-alert"
    />

    <template v-if="canUsePage">
      <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="企业名称 / 岗位名称" clearable />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 150px">
            <el-option
              v-for="(item, key) in INTERNSHIP_STATUS_OPTIONS"
              :key="key"
              :label="item.label"
              :value="key"
            />
          </el-select>
        </el-form-item>
      </AppSearch>

      <el-table v-loading="loading" :data="rows" stripe border>
        <el-table-column prop="companyName" label="实习企业" min-width="170" />
        <el-table-column prop="positionName" label="实习岗位" min-width="150" />
        <el-table-column label="实习周期" width="170">
          <template #default="{ row }">
            {{ row.startDate || '未填' }} ~ {{ row.endDate || '未填' }}
          </template>
        </el-table-column>
        <el-table-column label="当前节点" width="130">
          <template #default="{ row }">
            <span v-if="row.currentNodeName">{{ row.currentNodeName }}</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <AppStatusTag
              :status="row.status"
              :options="INTERNSHIP_STATUS_OPTIONS"
              size="small"
            />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="提交时间" width="170" />
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <AppButton v-if="canDetail" text type="primary" @click="openDetail(row)">详情</AppButton>
            <AppButton v-if="canEditRow(row)" text type="primary" @click="openEdit(row)">编辑</AppButton>
            <AppButton
              v-if="canResubmit && row.status === 'RETURNED'"
              text
              type="success"
              @click="resubmit(row)"
            >
              重新提交
            </AppButton>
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

      <p class="page-tip">
        <ElTag type="info" effect="plain" size="small">规则</ElTag>
        同一时间只能有一条进行中的实习申请（审批中 / 已退回 / 审批通过）；审批通过后才能提交实习日志。
      </p>
    </template>

    <AppDialog
      v-model="dialogVisible"
      :title="editingId === null ? '新建实习申请' : '编辑实习申请'"
      width="640px"
      :confirm-loading="saving"
      @confirm="submitForm"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="实习企业" prop="companyName">
          <el-input v-model="form.companyName" maxlength="100" show-word-limit placeholder="如：成都天府软件有限公司" />
        </el-form-item>
        <el-form-item label="实习岗位" prop="positionName">
          <el-input v-model="form.positionName" maxlength="100" show-word-limit placeholder="如：后端开发实习生" />
        </el-form-item>
        <el-form-item label="企业导师">
          <el-input v-model="form.mentorName" maxlength="50" placeholder="选填，填写导师姓名便于对接" />
        </el-form-item>
        <el-form-item label="开始日期" prop="startDate">
          <el-date-picker
            v-model="form.startDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择开始日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="结束日期" prop="endDate">
          <el-date-picker
            v-model="form.endDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择结束日期"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="实习说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="实习内容、工作安排、住宿与安全保障等"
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

.list-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.page-tip {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 12px 0 0;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.muted {
  color: var(--app-text-secondary);
}
</style>
