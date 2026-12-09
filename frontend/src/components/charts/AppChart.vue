<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import {
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsType } from 'echarts/core'
import type { EChartsOption } from 'echarts'

echarts.use([
  BarChart,
  LineChart,
  PieChart,
  GridComponent,
  LegendComponent,
  TitleComponent,
  TooltipComponent,
  CanvasRenderer
])

const props = withDefaults(
  defineProps<{
    option: EChartsOption
    height?: string | number
    loading?: boolean
    theme?: string
  }>(),
  {
    height: '320px',
    loading: false,
    theme: ''
  }
)

const chartRef = ref<HTMLDivElement>()
let chart: EChartsType | null = null
let resizeObserver: ResizeObserver | null = null

function renderChart() {
  if (!chartRef.value) {
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value, props.theme || undefined)
  }
  chart.setOption(props.option, true)
}

onMounted(() => {
  renderChart()
  if (props.loading) {
    chart?.showLoading('default', { text: '加载中', color: '#1f5f99' })
  }
  if (chartRef.value) {
    resizeObserver = new ResizeObserver(() => chart?.resize())
    resizeObserver.observe(chartRef.value)
  }
})

watch(
  () => props.option,
  () => renderChart(),
  { deep: true }
)

watch(
  () => props.loading,
  (value) => {
    if (value) {
      chart?.showLoading('default', { text: '加载中', color: '#1f5f99' })
    } else {
      chart?.hideLoading()
    }
  }
)

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div
    ref="chartRef"
    class="app-chart"
    :style="{ height: typeof height === 'number' ? `${height}px` : height }"
  />
</template>

<style scoped>
.app-chart {
  width: 100%;
}
</style>
