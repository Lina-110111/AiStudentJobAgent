<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  ElDatePicker,
  ElDialog,
  ElFormItem,
  ElInput,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElSelect,
  ElTag,
  type FormRules
} from 'element-plus'

import { policiesApi } from '@/api/policies'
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
  PolicyCategory,
  PolicyListItem,
  PolicyPageQuery,
  PolicySavePayload
} from '@/types/policy'

interface PolicyForm {
  categoryId: number | undefined
  title: string
  issuingDepartment: string
  publishDate: string | null
  sourceUrl: string
  status: string
  content: string
}

const authStore = useAuthStore()
const loading = ref(false)
const policies = ref<PolicyListItem[]>([])
const categories = ref<PolicyCategory[]>([])
const total = ref(0)
const query = reactive<PolicyPageQuery>({
  page: 1,
  size: 10,
  keyword: '',
  status: ''
})

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<InstanceType<typeof AppForm>>()
const form = reactive<PolicyForm>(emptyForm())
const formModel = form as unknown as Record<string, unknown>
const formRules: FormRules = {
  categoryId: [{ required: true, message: '请选择政策分类', trigger: 'change' }],
  title: [{ required: true, message: '请输入政策标题', trigger: 'blur' }],
  content: [{ required: true, message: '请输入政策正文', trigger: 'blur' }]
}

const statusOptions = {
  PUBLISHED: { label: '已发布', type: 'success' as const },
  DRAFT: { label: '草稿', type: 'info' as const },
  OFFLINE: { label: '已下架', type: 'danger' as const }
}
const statusSelectOptions = [
  { label: '已发布', value: 'PUBLISHED' },
  { label: '草稿', value: 'DRAFT' },
  { label: '已下架', value: 'OFFLINE' }
]
const columns: AppTableColumn[] = [
  { prop: 'title', label: '政策标题', minWidth: 260 },
  { prop: 'categoryName', label: '分类', minWidth: 130 },
  { prop: 'status', label: '状态', width: 100 },
  { prop: 'dataSource', label: '数据来源', width: 100 },
  { prop: 'publishDate', label: '发布日期', width: 115 },
  { prop: 'updatedAt', label: '更新时间', minWidth: 165 }
]
const tableData = computed(
  () => policies.value as unknown as Record<string, unknown>[]
)
const canCreate = computed(() => authStore.hasPermission('button.policy.create'))
const canUpdate = computed(() => authStore.hasPermission('button.policy.update'))
const canChangeStatus = computed(() =>
  authStore.hasPermission('button.policy.status')
)
const canRebuild = computed(() => authStore.hasPermission('button.policy.chunks'))

async function loadCategories() {
  categories.value = await policiesApi.categories()
}

async function loadPage() {
  loading.value = true
  try {
    const result = await policiesApi.page({
      ...query,
      keyword: query.keyword?.trim() || undefined,
      status: query.status || undefined
    })
    policies.value = result.records
    total.value = result.total
    query.page = result.page
    query.size = result.size
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  Object.assign(query, { page: 1, size: 10, keyword: '', status: '' })
  void loadPage()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

async function openEdit(policyId: number) {
  const detail = await policiesApi.detail(policyId)
  editingId.value = detail.id
  Object.assign(form, {
    categoryId: detail.categoryId,
    title: detail.title,
    issuingDepartment: detail.issuingDepartment ?? '',
    publishDate: detail.publishDate ?? '',
    sourceUrl: detail.sourceUrl ?? '',
    status: detail.status,
    content: detail.content
  })
  dialogVisible.value = true
}

async function save() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  const payload: PolicySavePayload = {
    categoryId: form.categoryId as number,
    title: form.title.trim(),
    issuingDepartment: form.issuingDepartment.trim() || undefined,
    publishDate: form.publishDate || null,
    content: form.content.trim(),
    sourceUrl: form.sourceUrl.trim() || undefined,
    status: form.status
  }
  saving.value = true
  try {
    if (editingId.value) {
      await policiesApi.update(editingId.value, payload)
      ElMessage.success('政策已更新，知识片段已重建')
    } else {
      await policiesApi.create(payload)
      ElMessage.success('政策已创建，知识片段已生成')
    }
    dialogVisible.value = false
    await loadPage()
  } finally {
    saving.value = false
  }
}

async function changeStatus(policy: PolicyListItem) {
  const nextStatus = policy.status === 'PUBLISHED' ? 'OFFLINE' : 'PUBLISHED'
  const action = nextStatus === 'PUBLISHED' ? '上架' : '下架'
  try {
    await ElMessageBox.confirm(
      `确定${action}政策“${policy.title}”吗？`,
      `${action}政策`,
      { type: nextStatus === 'OFFLINE' ? 'warning' : 'info' }
    )
  } catch {
    return
  }
  await policiesApi.updateStatus(policy.id, nextStatus)
  ElMessage.success(`政策已${action}`)
  await loadPage()
}

async function rebuildChunks(policy: PolicyListItem) {
  try {
    await ElMessageBox.confirm(
      `将按正文重新切分政策“${policy.title}”的知识片段，确定继续吗？`,
      '重建知识片段',
      { type: 'info' }
    )
  } catch {
    return
  }
  const result = await policiesApi.rebuildChunks(policy.id)
  ElMessage.success(`已重建 ${result.chunkCount} 个知识片段`)
  await loadPage()
}

function emptyForm(): PolicyForm {
  return {
    categoryId: undefined,
    title: '',
    issuingDepartment: '',
    publishDate: '',
    sourceUrl: '',
    status: 'PUBLISHED',
    content: ''
  }
}

onMounted(async () => {
  await loadCategories()
  await loadPage()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="政策知识库管理"
      description="维护就业政策标题、正文、发布部门与来源；保存后自动按句切分知识片段，供政策问答检索使用。"
    >
      <template #actions>
        <AppButton v-if="canCreate" type="primary" @click="openCreate">
          新增政策
        </AppButton>
      </template>
    </AppPageHeader>

    <AppSearch :loading="loading" @search="loadPage" @reset="resetQuery">
      <ElFormItem label="关键词">
        <ElInput
          v-model="query.keyword"
          placeholder="标题、发布部门或正文关键词"
          clearable
          style="width: 260px"
        />
      </ElFormItem>
      <ElFormItem label="状态">
        <ElSelect
          v-model="query.status"
          placeholder="全部状态"
          clearable
          style="width: 150px"
        >
          <ElOption
            v-for="option in statusSelectOptions"
            :key="option.value"
            :label="option.label"
            :value="option.value"
          />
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
      <template #cell-status="{ value }">
        <AppStatusTag :status="String(value)" :options="statusOptions" />
      </template>
      <template #cell-dataSource="{ value }">
        <ElTag :type="value === 'DEMO' ? 'warning' : 'success'" size="small">
          {{ value === 'DEMO' ? '演示数据' : '正式数据' }}
        </ElTag>
      </template>
      <template #actions="{ row }">
        <div class="row-actions">
          <AppButton
            v-if="canUpdate"
            text
            type="primary"
            @click="openEdit(Number(row.id))"
          >
            编辑
          </AppButton>
          <AppButton
            v-if="canChangeStatus"
            text
            :type="row.status === 'PUBLISHED' ? 'warning' : 'success'"
            @click="changeStatus(row as unknown as PolicyListItem)"
          >
            {{ row.status === 'PUBLISHED' ? '下架' : '上架' }}
          </AppButton>
          <AppButton
            v-if="canRebuild"
            text
            type="primary"
            @click="rebuildChunks(row as unknown as PolicyListItem)"
          >
            重建片段
          </AppButton>
        </div>
      </template>
    </AppTable>

    <ElDialog
      v-model="dialogVisible"
      :title="editingId ? '编辑政策' : '新增政策'"
      width="760px"
      destroy-on-close
      :close-on-click-modal="false"
    >
      <AppForm
        ref="formRef"
        :model="formModel"
        :rules="formRules"
        label-position="top"
        @submit="save"
      >
        <div class="dialog-grid">
          <ElFormItem label="政策分类" prop="categoryId">
            <ElSelect v-model="form.categoryId" placeholder="请选择分类">
              <ElOption
                v-for="category in categories"
                :key="category.id"
                :label="category.categoryName"
                :value="category.id"
              />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="政策状态">
            <ElSelect v-model="form.status">
              <ElOption
                v-for="option in statusSelectOptions"
                :key="option.value"
                :label="option.label"
                :value="option.value"
              />
            </ElSelect>
          </ElFormItem>
        </div>
        <ElFormItem label="政策标题" prop="title">
          <ElInput v-model="form.title" maxlength="200" show-word-limit />
        </ElFormItem>
        <div class="dialog-grid">
          <ElFormItem label="发布部门">
            <ElInput v-model="form.issuingDepartment" maxlength="100" />
          </ElFormItem>
          <ElFormItem label="发布日期">
            <ElDatePicker
              v-model="form.publishDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择日期"
              style="width: 100%"
            />
          </ElFormItem>
        </div>
        <ElFormItem label="来源链接">
          <ElInput v-model="form.sourceUrl" placeholder="可选，政策原文链接" />
        </ElFormItem>
        <ElFormItem label="政策正文" prop="content">
          <ElInput
            v-model="form.content"
            type="textarea"
            :rows="10"
            maxlength="20000"
            show-word-limit
            placeholder="请输入政策正文，保存后系统会按句切分知识片段"
          />
        </ElFormItem>
        <div class="dialog-actions">
          <AppButton @click="dialogVisible = false">取消</AppButton>
          <AppButton type="primary" native-type="submit" :loading="saving">
            保存
          </AppButton>
        </div>
      </AppForm>
    </ElDialog>
  </div>
</template>

<style scoped>
.row-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 2px;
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

@media (max-width: 760px) {
  .dialog-grid {
    grid-template-columns: 1fr;
  }
}
</style>
