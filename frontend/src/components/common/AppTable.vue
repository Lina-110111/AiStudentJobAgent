<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElPagination, ElTable, ElTableColumn } from 'element-plus'

export interface AppTableColumn {
  prop: string
  label: string
  width?: string | number
  minWidth?: string | number
  align?: 'left' | 'center' | 'right'
  formatter?: (row: Record<string, unknown>, value: unknown) => string
}

const props = withDefaults(
  defineProps<{
    columns: AppTableColumn[]
    data: Array<Record<string, unknown>>
    loading?: boolean
    rowKey?: string
    height?: string | number
    stripe?: boolean
    showPagination?: boolean
    total?: number
    page?: number
    size?: number
    pageSizes?: number[]
  }>(),
  {
    loading: false,
    rowKey: 'id',
    height: undefined,
    stripe: true,
    showPagination: false,
    total: 0,
    page: 1,
    size: 10,
    pageSizes: () => [10, 20, 50, 100]
  }
)

const emit = defineEmits<{
  'page-change': [page: number, size: number]
}>()

const currentPage = ref(props.page)
const currentSize = ref(props.size)

watch(
  () => props.page,
  (value) => {
    currentPage.value = value
  }
)

watch(
  () => props.size,
  (value) => {
    currentSize.value = value
  }
)

function handlePageChange() {
  emit('page-change', currentPage.value, currentSize.value)
}

defineExpose({
  setPage(page: number, size: number) {
    currentPage.value = page
    currentSize.value = size
  }
})
</script>

<template>
  <div class="app-table">
    <el-table
      v-loading="loading"
      :data="data"
      :row-key="rowKey"
      :height="height"
      :stripe="stripe"
      empty-text="暂无数据"
    >
      <el-table-column
        v-for="column in columns"
        :key="column.prop"
        :prop="column.prop"
        :label="column.label"
        :width="column.width"
        :min-width="column.minWidth"
        :align="column.align ?? 'left'"
      >
        <template #default="{ row }">
          <slot
            :name="`cell-${column.prop}`"
            :row="row"
            :value="row[column.prop]"
          >
            {{
              column.formatter
                ? column.formatter(row, row[column.prop])
                : (row[column.prop] ?? '-')
            }}
          </slot>
        </template>
      </el-table-column>
      <el-table-column v-if="$slots.actions" label="操作" width="160" align="center">
        <template #default="{ row }">
          <slot name="actions" :row="row" />
        </template>
      </el-table-column>
    </el-table>

    <div v-if="showPagination" class="app-table__pagination">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="currentSize"
        background
        layout="total, sizes, prev, pager, next"
        :total="total"
        :page-sizes="pageSizes"
        @current-change="handlePageChange"
        @size-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.app-table__pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 16px;
}
</style>
