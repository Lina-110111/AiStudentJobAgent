<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ElAlert,
  ElDescriptions,
  ElDescriptionsItem,
  ElDrawer,
  ElFormItem,
  ElInput,
  ElOption,
  ElSelect,
  ElTag
} from 'element-plus'

import { policiesApi } from '@/api/policies'
import AppButton from '@/components/common/AppButton.vue'
import AppPageHeader from '@/components/common/AppPageHeader.vue'
import AppSearch from '@/components/common/AppSearch.vue'
import AppTable, {
  type AppTableColumn
} from '@/components/common/AppTable.vue'
import type {
  PolicyCategory,
  PolicyDetail,
  PolicyListItem,
  PolicyPageQuery
} from '@/types/policy'

const router = useRouter()
const loading = ref(false)
const policies = ref<PolicyListItem[]>([])
const categories = ref<PolicyCategory[]>([])
const total = ref(0)
const query = reactive<PolicyPageQuery>({
  page: 1,
  size: 10,
  keyword: '',
  categoryId: undefined
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<PolicyDetail | null>(null)

const columns: AppTableColumn[] = [
  { prop: 'title', label: '政策标题', minWidth: 260 },
  { prop: 'categoryName', label: '分类', minWidth: 140 },
  { prop: 'issuingDepartment', label: '发布部门', minWidth: 180 },
  { prop: 'publishDate', label: '发布日期', width: 120 },
  { prop: 'dataSource', label: '数据来源', width: 110 },
  { prop: 'updatedAt', label: '更新时间', minWidth: 165 }
]
const tableData = computed(
  () => policies.value as unknown as Record<string, unknown>[]
)

async function loadCategories() {
  categories.value = await policiesApi.categories()
}

async function loadPage() {
  loading.value = true
  try {
    const result = await policiesApi.page({
      ...query,
      keyword: query.keyword?.trim() || undefined,
      categoryId: query.categoryId || undefined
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
  Object.assign(query, {
    page: 1,
    size: 10,
    keyword: '',
    categoryId: undefined
  })
  void loadPage()
}

function changeCategory(value: number | undefined) {
  query.categoryId = value
  query.page = 1
  void loadPage()
}

async function openDetail(policyId: number) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await policiesApi.detail(policyId)
  } finally {
    detailLoading.value = false
  }
}

function goQa() {
  void router.push('/policies/qa')
}

onMounted(async () => {
  await loadCategories()
  await loadPage()
})
</script>

<template>
  <div class="page-shell">
    <AppPageHeader
      title="就业政策中心"
      description="浏览就业、创业、落户、档案等政策资料，可按分类筛选并查看政策正文。标记为演示数据的条目不代表官方文件。"
    >
      <template #actions>
        <AppButton type="primary" @click="goQa">政策智能问答</AppButton>
      </template>
    </AppPageHeader>

    <ElAlert
      type="warning"
      :closable="false"
      show-icon
      title="数据说明"
      description="当前知识库包含课程项目准备的演示政策数据（dataSource=DEMO），仅用于功能演示，办理业务请以官方文件为准。"
      class="policy-alert"
    />

    <div class="category-bar">
      <ElTag
        :effect="query.categoryId ? 'plain' : 'dark'"
        class="category-tag"
        @click="changeCategory(undefined)"
      >
        全部（{{ categories.reduce((sum, item) => sum + item.policyCount, 0) }}）
      </ElTag>
      <ElTag
        v-for="category in categories"
        :key="category.id"
        :effect="query.categoryId === category.id ? 'dark' : 'plain'"
        class="category-tag"
        @click="changeCategory(category.id)"
      >
        {{ category.categoryName }}（{{ category.policyCount }}）
      </ElTag>
    </div>

    <AppSearch :loading="loading" @search="loadPage" @reset="resetQuery">
      <ElFormItem label="关键词">
        <ElInput
          v-model="query.keyword"
          placeholder="政策标题、发布部门或正文关键词"
          clearable
          style="width: 280px"
        />
      </ElFormItem>
      <ElFormItem label="分类">
        <ElSelect
          v-model="query.categoryId"
          placeholder="全部分类"
          clearable
          style="width: 180px"
          @change="changeCategory"
        >
          <ElOption
            v-for="category in categories"
            :key="category.id"
            :label="category.categoryName"
            :value="category.id"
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
      <template #cell-title="{ row }">
        <AppButton text type="primary" @click="openDetail(Number(row.id))">
          {{ row.title }}
        </AppButton>
      </template>
      <template #cell-dataSource="{ value }">
        <ElTag
          :type="value === 'DEMO' ? 'warning' : 'success'"
          size="small"
          effect="light"
        >
          {{ value === 'DEMO' ? '演示数据' : '正式数据' }}
        </ElTag>
      </template>
      <template #actions="{ row }">
        <AppButton text type="primary" @click="openDetail(Number(row.id))">
          查看详情
        </AppButton>
      </template>
    </AppTable>

    <ElDrawer v-model="detailVisible" title="政策详情" size="680px">
      <div v-loading="detailLoading" class="policy-detail">
        <template v-if="detail">
          <h2 class="policy-detail__title">{{ detail.title }}</h2>
          <ElDescriptions :column="2" border>
            <ElDescriptionsItem label="所属分类">
              {{ detail.categoryName || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="发布部门">
              {{ detail.issuingDepartment || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="发布日期">
              {{ detail.publishDate || '-' }}
            </ElDescriptionsItem>
            <ElDescriptionsItem label="知识片段">
              {{ detail.chunkCount }} 段
            </ElDescriptionsItem>
          </ElDescriptions>
          <ElAlert
            v-if="detail.dataSource === 'DEMO'"
            class="policy-detail__alert"
            type="warning"
            :closable="false"
            show-icon
            title="演示政策数据"
            description="该条内容为课程项目演示数据，不代表官方文件原文。"
          />
          <div class="policy-detail__content">{{ detail.content }}</div>
          <p v-if="detail.sourceUrl" class="policy-detail__source">
            来源链接：
            <a :href="detail.sourceUrl" target="_blank" rel="noopener noreferrer">
              {{ detail.sourceUrl }}
            </a>
          </p>
        </template>
      </div>
    </ElDrawer>
  </div>
</template>

<style scoped>
.policy-alert {
  margin-bottom: 16px;
}

.category-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 16px;
}

.category-tag {
  cursor: pointer;
}

.policy-detail__title {
  margin: 0 0 16px;
  color: #182230;
  font-size: 20px;
  line-height: 1.5;
}

.policy-detail__alert {
  margin-top: 16px;
}

.policy-detail__content {
  margin-top: 18px;
  color: #344054;
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-wrap;
}

.policy-detail__source {
  color: var(--app-text-secondary);
  font-size: 13px;
  word-break: break-all;
}
</style>
