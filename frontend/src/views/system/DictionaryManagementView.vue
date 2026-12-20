<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import {
  ElDrawer,
  ElForm,
  ElFormItem,
  ElInput,
  ElInputNumber,
  ElLoading,
  ElMessage,
  ElMessageBox,
  ElOption,
  ElPagination,
  ElSelect,
  ElSwitch,
  ElTable,
  ElTableColumn,
  ElTag
} from 'element-plus'

import { dictionariesApi } from '@/api/dictionaries'
import AppButton from '@/components/common/AppButton.vue'
import AppDialog from '@/components/common/AppDialog.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import type {
  DictionaryDetail,
  DictionaryItemPayload,
  DictionaryTypePayload,
  DictionaryTypeRow
} from '@/types/dictionary'

const vLoading = ElLoading.directive
const loading = ref(false)
const rows = ref<DictionaryTypeRow[]>([])
const total = ref(0)
const query = reactive({ page: 1, size: 10, keyword: '', status: undefined as number | undefined })

const typeDialogVisible = ref(false)
const typeSaving = ref(false)
const editingTypeCode = ref<string | null>(null)
const typeForm = reactive<DictionaryTypePayload>({ dictCode: '', dictName: '', description: '' })

const itemsVisible = ref(false)
const currentDictionary = ref<DictionaryDetail | null>(null)
const itemDialogVisible = ref(false)
const itemSaving = ref(false)
const editingItemId = ref<number | null>(null)
const itemForm = reactive<DictionaryItemPayload>({
  itemValue: '',
  itemLabel: '',
  sortNo: 0,
  status: 1,
  remark: ''
})

async function loadTypes() {
  loading.value = true
  try {
    const result = await dictionariesApi.page({
      page: query.page,
      size: query.size,
      keyword: query.keyword.trim() || undefined,
      status: query.status
    })
    rows.value = result.records
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.status = undefined
  query.page = 1
  void loadTypes()
}

function openCreateType() {
  editingTypeCode.value = null
  Object.assign(typeForm, { dictCode: '', dictName: '', description: '' })
  typeDialogVisible.value = true
}

function openEditType(row: DictionaryTypeRow) {
  editingTypeCode.value = row.dictCode
  Object.assign(typeForm, {
    dictCode: row.dictCode,
    dictName: row.dictName,
    description: row.description ?? ''
  })
  typeDialogVisible.value = true
}

async function saveType() {
  if (!typeForm.dictCode.trim() || !typeForm.dictName.trim()) {
    ElMessage.warning('请填写字典编码和名称')
    return
  }
  typeSaving.value = true
  try {
    const payload = {
      dictCode: typeForm.dictCode.trim(),
      dictName: typeForm.dictName.trim(),
      description: typeForm.description?.trim() || undefined
    }
    if (editingTypeCode.value) {
      await dictionariesApi.updateType(editingTypeCode.value, payload)
    } else {
      await dictionariesApi.createType(payload)
    }
    ElMessage.success(editingTypeCode.value ? '字典已更新' : '字典已创建')
    typeDialogVisible.value = false
    await loadTypes()
  } finally {
    typeSaving.value = false
  }
}

async function toggleTypeStatus(row: DictionaryTypeRow) {
  const status = row.status === 1 ? 0 : 1
  await dictionariesApi.updateStatus(row.dictCode, status)
  ElMessage.success(status === 1 ? '字典已启用' : '字典已停用')
  await loadTypes()
}

async function openItems(row: DictionaryTypeRow) {
  currentDictionary.value = await dictionariesApi.items(row.dictCode)
  itemsVisible.value = true
}

function openCreateItem() {
  editingItemId.value = null
  Object.assign(itemForm, { itemValue: '', itemLabel: '', sortNo: 0, status: 1, remark: '' })
  itemDialogVisible.value = true
}

function openEditItem(item: DictionaryDetail['items'][number]) {
  editingItemId.value = item.id ?? null
  Object.assign(itemForm, {
    itemValue: item.itemValue,
    itemLabel: item.itemLabel,
    sortNo: item.sortNo,
    status: item.status,
    remark: item.remark ?? ''
  })
  itemDialogVisible.value = true
}

async function saveItem() {
  if (!currentDictionary.value) return
  if (!itemForm.itemValue.trim() || !itemForm.itemLabel.trim()) {
    ElMessage.warning('请填写字典值和显示文本')
    return
  }
  itemSaving.value = true
  try {
    const payload: DictionaryItemPayload = {
      itemValue: itemForm.itemValue.trim(),
      itemLabel: itemForm.itemLabel.trim(),
      sortNo: Number(itemForm.sortNo) || 0,
      status: itemForm.status,
      remark: itemForm.remark?.trim() || undefined
    }
    currentDictionary.value = editingItemId.value
      ? await dictionariesApi.updateItem(editingItemId.value, payload)
      : await dictionariesApi.createItem(currentDictionary.value.dictCode, payload)
    itemDialogVisible.value = false
    ElMessage.success('字典项已保存')
    await loadTypes()
  } finally {
    itemSaving.value = false
  }
}

async function deleteItem(item: DictionaryDetail['items'][number]) {
  await ElMessageBox.confirm(`确定删除“${item.itemLabel}”吗？`, '删除字典项', {
    type: 'warning'
  })
  if (item.id) {
    await dictionariesApi.deleteItem(item.id)
    if (currentDictionary.value) {
      currentDictionary.value = await dictionariesApi.items(currentDictionary.value.dictCode)
    }
    ElMessage.success('字典项已删除')
    await loadTypes()
  }
}

onMounted(loadTypes)
</script>

<template>
  <div class="page-shell">
    <AppPageHeader title="运行时数据字典" description="系统状态、角色和业务枚举由数据库统一维护，修改后刷新页面即可使用。">
      <template #actions>
        <AppButton type="primary" @click="openCreateType">新增字典</AppButton>
      </template>
    </AppPageHeader>

    <AppSearch :loading="loading" @search="loadTypes" @reset="resetQuery">
      <el-form-item label="关键词">
        <el-input v-model="query.keyword" clearable placeholder="字典编码或名称" />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable style="width: 120px">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
    </AppSearch>

    <el-table v-loading="loading" :data="rows" stripe border>
      <el-table-column prop="dictCode" label="字典编码" min-width="160" />
      <el-table-column prop="dictName" label="字典名称" min-width="140" />
      <el-table-column prop="description" label="说明" min-width="220" show-overflow-tooltip />
      <el-table-column prop="itemCount" label="字典项" width="90" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'">
            {{ row.status === 1 ? '启用' : '停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <AppButton text type="primary" @click="openItems(row)">字典项</AppButton>
          <AppButton text type="primary" @click="openEditType(row)">编辑</AppButton>
          <AppButton text @click="toggleTypeStatus(row)">{{ row.status === 1 ? '停用' : '启用' }}</AppButton>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="[10, 20, 50]"
        @change="loadTypes"
      />
    </div>

    <AppDialog v-model="typeDialogVisible" :title="editingTypeCode ? '编辑字典' : '新增字典'" :confirm-loading="typeSaving" @confirm="saveType">
      <el-form label-width="90px">
        <el-form-item label="字典编码" required>
          <el-input v-model="typeForm.dictCode" :disabled="Boolean(editingTypeCode)" maxlength="100" />
        </el-form-item>
        <el-form-item label="字典名称" required>
          <el-input v-model="typeForm.dictName" maxlength="100" />
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="typeForm.description" type="textarea" maxlength="255" />
        </el-form-item>
      </el-form>
    </AppDialog>

    <el-drawer v-model="itemsVisible" :title="`字典项 - ${currentDictionary?.dictName ?? ''}`" size="760px">
      <div class="drawer-actions">
        <code>{{ currentDictionary?.dictCode }}</code>
        <AppButton type="primary" @click="openCreateItem">新增字典项</AppButton>
      </div>
      <el-table :data="currentDictionary?.items ?? []" stripe border>
        <el-table-column prop="itemValue" label="值" min-width="130" />
        <el-table-column prop="itemLabel" label="显示文本" min-width="140" />
        <el-table-column prop="sortNo" label="排序" width="80" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">{{ row.status === 1 ? '启用' : '停用' }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="130" />
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <AppButton text type="primary" @click="openEditItem(row)">编辑</AppButton>
            <AppButton text type="danger" @click="deleteItem(row)">删除</AppButton>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>

    <AppDialog v-model="itemDialogVisible" :title="editingItemId ? '编辑字典项' : '新增字典项'" :confirm-loading="itemSaving" @confirm="saveItem">
      <el-form label-width="90px">
        <el-form-item label="字典值" required><el-input v-model="itemForm.itemValue" maxlength="100" /></el-form-item>
        <el-form-item label="显示文本" required><el-input v-model="itemForm.itemLabel" maxlength="100" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="itemForm.sortNo" :min="0" :max="99999" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="itemForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="itemForm.remark" maxlength="255" /></el-form-item>
      </el-form>
    </AppDialog>
  </div>
</template>

<style scoped>
.pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}

.drawer-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}
</style>
