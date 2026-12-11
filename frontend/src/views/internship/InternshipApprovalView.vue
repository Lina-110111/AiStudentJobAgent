<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAlert,
  ElForm,
  ElFormItem,
  ElInput,
  ElLoading,
  ElMessage,
  ElOption,
  ElPagination,
  ElRadio,
  ElRadioGroup,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag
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
  type InternshipListItem
} from '@/types/internship'

type ActionMode = 'approve' | 'return' | 'reject'

const router = useRouter()
const authStore = useAuthStore()

const vLoading = ElLoading.directive

const canView = computed(() => authStore.hasPermission('page.internship.approval'))
const canApprove = computed(() => authStore.hasPermission('api.internship.approve'))
const canReturn = computed(() => authStore.hasPermission('api.internship.return'))
const canReject = computed(() => authStore.hasPermission('api.internship.reject'))
const canDetail = computed(() => authStore.hasPermission('page.internship.detail'))

const loading = ref(false)
const rows = ref<InternshipListItem[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const query = reactive({ status: 'IN_REVIEW', keyword: '' })

const dialogVisible = ref(false)
const dialogTitle = ref('审批')
const mode = ref<ActionMode>('approve')
const current = ref<InternshipListItem | null>(null)
const comment = ref('')
const submitting = ref(false)

const needComment = computed(() => mode.value === 'return' || mode.value === 'reject')

const dialogTip = computed(() => {
  if (mode.value === 'approve') {
    return '通过后将流转到下一个审批节点；院系管理员通过后流程结束并通知学生。'
  }
  if (mode.value === 'return') {
    return '退回后学生可修改内容并重新提交，重新提交会回到当前节点。'
  }
  return '驳回为终态，流程直接结束，学生不能重新提交，请谨慎操作。'
})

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
  query.status = 'IN_REVIEW'
  query.keyword = ''
  page.value = 1
  void loadRows()
}

function handlePageChange(currentPage: number, pageSize: number) {
  page.value = currentPage
  size.value = pageSize
  void loadRows()
}

function openDialog(row: InternshipListItem, target: ActionMode) {
  current.value = row
  mode.value = target
  comment.value = ''
  dialogTitle.value =
    target === 'approve' ? '审批通过' : target === 'return' ? '退回修改' : '驳回申请'
  dialogVisible.value = true
}

async function submitAction() {
  if (!current.value) {
    return
  }
  if (needComment.value && !comment.value.trim()) {
    ElMessage.warning(mode.value === 'return' ? '请填写退回意见' : '请填写驳回原因')
    return
  }
  submitting.value = true
  try {
    const id = current.value.id
    if (mode.value === 'approve') {
      await internshipApi.approve(id, comment.value.trim() || undefined)
      ElMessage.success('审批已通过')
    } else if (mode.value === 'return') {
      await internshipApi.returnBack(id, comment.value.trim())
      ElMessage.success('已退回学生修改')
    } else {
      await internshipApi.reject(id, comment.value.trim())
      ElMessage.success('申请已驳回')
    }
    dialogVisible.value = false
    void loadRows()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    submitting.value = false
  }
}

function openDetail(row: InternshipListItem) {
  void router.push({ name: 'internship-detail', params: { id: row.id } })
}

onMounted(() => {
  if (canView.value) {
    void loadRows()
  }
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="实习审批"
      description="按流程节点审批学生实习申请：企业导师（HR）→ 辅导员 → 院系管理员。当前登录账号仅能看到分配给自己的待办。"
    />

    <el-alert
      v-if="!canView"
      title="当前账号没有实习审批页面权限；企业 HR、辅导员、院系管理员可在此处理审批。"
      type="warning"
      :closable="false"
      show-icon
      class="role-alert"
    />

    <template v-if="canView">
      <AppSearch :loading="loading" @search="handleSearch" @reset="handleReset">
        <el-form-item label="关键词">
          <el-input v-model="query.keyword" placeholder="企业名称 / 岗位名称 / 学生" clearable />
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
        <el-table-column label="学生" min-width="100">
          <template #default="{ row }">
            <div class="student-cell">
              <strong>{{ row.studentName || '—' }}</strong>
              <small>{{ row.studentNo || '未绑定学号' }}</small>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="className" label="班级" min-width="110" show-overflow-tooltip />
        <el-table-column prop="companyName" label="实习企业" min-width="150" show-overflow-tooltip />
        <el-table-column prop="positionName" label="岗位" min-width="120" show-overflow-tooltip />
        <el-table-column label="周期" width="160">
          <template #default="{ row }">
            {{ row.startDate || '未填' }} ~ {{ row.endDate || '未填' }}
          </template>
        </el-table-column>
        <el-table-column label="当前节点" width="100">
          <template #default="{ row }">
            {{ row.currentNodeName || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="92">
          <template #default="{ row }">
            <AppStatusTag :status="row.status" :options="INTERNSHIP_STATUS_OPTIONS" size="small" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="center" fixed="right">
          <template #default="{ row }">
            <AppButton v-if="canDetail" text type="primary" @click="openDetail(row)">详情</AppButton>
            <AppButton
              v-if="canApprove && row.status === 'IN_REVIEW'"
              text
              type="success"
              @click="openDialog(row, 'approve')"
            >
              通过
            </AppButton>
            <AppButton
              v-if="canReturn && row.status === 'IN_REVIEW'"
              text
              type="warning"
              @click="openDialog(row, 'return')"
            >
              退回
            </AppButton>
            <AppButton
              v-if="canReject && row.status === 'IN_REVIEW'"
              text
              type="danger"
              @click="openDialog(row, 'reject')"
            >
              驳回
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
        <ElTag type="info" effect="plain" size="small">说明</ElTag>
        院系管理员审批会校验数据范围（同院系学生）；企业导师未指定时，任意 HR 均可审批企业节点。
      </p>
    </template>

    <AppDialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="560px"
      :confirm-loading="submitting"
      confirm-text="确认提交"
      @confirm="submitAction"
    >
      <p v-if="current" class="dialog-target">
        {{ current.studentName }} · {{ current.companyName }} · {{ current.positionName }}
      </p>
      <el-alert :title="dialogTip" type="info" :closable="false" show-icon class="dialog-tip" />
      <el-form label-width="90px">
        <el-form-item label="审批动作">
          <el-radio-group v-model="mode">
            <el-radio value="approve" :disabled="!canApprove">通过</el-radio>
            <el-radio value="return" :disabled="!canReturn">退回</el-radio>
            <el-radio value="reject" :disabled="!canReject">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="needComment ? '审批意见' : '意见（选填）'" :required="needComment">
          <el-input
            v-model="comment"
            type="textarea"
            :rows="4"
            maxlength="500"
            show-word-limit
            :placeholder="needComment ? '请填写原因，学生会在详情页看到' : '可填写补充说明'"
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

.dialog-target {
  margin: 0 0 12px;
  color: #182230;
  font-weight: 600;
}

.dialog-tip {
  margin-bottom: 14px;
}

.student-cell {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}

.student-cell small {
  color: var(--app-text-secondary);
  font-size: 12px;
}
</style>
