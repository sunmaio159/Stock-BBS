<template>
  <div class="sentiment-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Sentiment</div>
        <h1 class="page-title">情感趋势</h1>
        <p class="page-desc">按天聚合股票情感得分，展示舆情倾向的时序变化。</p>
      </div>
      <div class="header-actions">
        <el-button @click="reload" :loading="loading">刷新</el-button>
      </div>
    </div>

    <div v-if="loading" class="loading-state">
      <el-skeleton :rows="4" animated />
    </div>

    <el-alert
      v-else-if="error"
      type="error"
      :closable="true"
      :title="error"
      show-icon
      @close="error = ''"
    />

    <template v-else>
      <!-- 股票选择 -->
      <el-card class="query-card" shadow="hover">
        <el-form class="query-form" :inline="true" @submit.prevent>
          <el-form-item label="股票代码">
            <el-input
              v-model.trim="currentCode"
              class="code-input"
              placeholder="输入或选择股票代码"
              clearable
              @keyup.enter="handleCodeChange"
            >
              <template #append>
                <el-button @click="handleCodeChange">分析</el-button>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item label="监控股票">
            <el-select v-model="selectedCode" class="stock-select" placeholder="选择监控股票" clearable @change="handleSelectCode">
              <el-option
                v-for="code in monitoredCodes"
                :key="code"
                :label="stockNames[code] || code"
                :value="code"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="天数">
            <el-select v-model="days" class="days-select" @change="loadData">
              <el-option :value="7" label="近 7 天" />
              <el-option :value="14" label="近 14 天" />
              <el-option :value="30" label="近 30 天" />
            </el-select>
          </el-form-item>
        </el-form>
      </el-card>

      <!-- 总览指标 -->
      <el-row :gutter="16" class="stat-row">
        <el-col :xs="12" :sm="6" v-for="stat in stats" :key="stat.label">
          <el-card class="stat-card" shadow="hover">
            <div class="stat-label">{{ stat.label }}</div>
            <div class="stat-value" :style="{ color: stat.color }">{{ stat.value }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-empty
        v-if="!historyData.length"
        class="empty-state"
        description="暂无情感数据，请先在采集看板采集该股票帖子"
      />

      <!-- 情感趋势折线图 -->
      <el-card class="chart-card" shadow="hover">
        <template #header>
          <div class="chart-header">
            <span class="chart-title">日均情感得分趋势</span>
          </div>
        </template>
        <div ref="lineChartRef" class="chart-container"></div>
      </el-card>

      <!-- 正负中占比堆叠图 -->
      <el-row :gutter="16">
        <el-col :xs="24" :lg="12">
          <el-card class="chart-card" shadow="hover">
            <template #header>
              <div class="chart-header">
                <span class="chart-title">情感分布（正面/中性/负面）</span>
              </div>
            </template>
            <div ref="barChartRef" class="chart-container"></div>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="12">
          <el-card class="chart-card" shadow="hover">
            <template #header>
              <div class="chart-header">
                <span class="chart-title">各情感类别占比</span>
              </div>
            </template>
            <div ref="pieChartRef" class="chart-container"></div>
          </el-card>
        </el-col>
      </el-row>
    </template>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getSentimentHistory, getMonitoredCodes } from '../api/board'
import echarts from '../utils/echarts'
import { debounce } from 'lodash-es'
import { DEFAULT_STOCK_CODES } from '../constants'

const fallbackCodes = DEFAULT_STOCK_CODES
const monitoredCodes = ref([])
const stockNames = reactive({})
const currentCode = ref('')
const selectedCode = ref('')
const days = ref(7)
const loading = ref(false)
const error = ref('')
const historyData = ref([])

const lineChartRef = ref(null)
const barChartRef = ref(null)
const pieChartRef = ref(null)
let lineChart = null
let barChart = null
let pieChart = null

const stats = computed(() => {
  const data = historyData.value
  if (!data.length) {
    return [
      { label: '覆盖天数', value: 0, color: '#409eff' },
      { label: '平均得分', value: '0.00', color: '#67c23a' },
      { label: '正面天数', value: 0, color: '#67c23a' },
      { label: '负面天数', value: 0, color: '#f56c6c' },
    ]
  }
  const avgScore = data.reduce((s, d) => s + d.avgScore, 0) / data.length
  const positiveDays = data.filter(d => d.avgScore > 0.5).length
  const negativeDays = data.filter(d => d.avgScore < -0.5).length
  return [
    { label: '覆盖天数', value: data.length, color: '#409eff' },
    { label: '平均得分', value: avgScore.toFixed(2), color: avgScore >= 0 ? '#67c23a' : '#f56c6c' },
    { label: '正面天数', value: positiveDays, color: '#67c23a' },
    { label: '负面天数', value: negativeDays, color: '#f56c6c' },
  ]
})

async function loadCodes() {
  try {
    const codeMap = await getMonitoredCodes()
    const codes = Object.keys(codeMap || {})
    monitoredCodes.value = codes.length ? codes : fallbackCodes
    if (codeMap) {
      Object.assign(stockNames, codeMap)
    }
  } catch {
    monitoredCodes.value = fallbackCodes
  }
  if (!currentCode.value && monitoredCodes.value.length) {
    currentCode.value = monitoredCodes.value[0]
    selectedCode.value = monitoredCodes.value[0]
  }
}

async function loadData() {
  if (!currentCode.value) return
  loading.value = true
  error.value = ''
  try {
    historyData.value = await getSentimentHistory(currentCode.value.trim(), days.value)
  } catch (err) {
    error.value = err?.message || '加载情感数据失败'
    historyData.value = []
  } finally {
    loading.value = false
    await nextTick()
    requestAnimationFrame(renderCharts)
  }
}

function handleSelectCode(code) {
  currentCode.value = code || currentCode.value
  loadData()
}

function handleCodeChange() {
  if (!currentCode.value) {
    ElMessage.warning('请先输入股票代码')
    return
  }
  selectedCode.value = monitoredCodes.value.includes(currentCode.value) ? currentCode.value : ''
  loadData()
}

async function reload() {
  await loadCodes()
  await loadData()
}

// ---- ECharts 渲染 ----
function renderCharts() {
  const data = historyData.value
  if (!data.length) {
    lineChart?.clear()
    barChart?.clear()
    pieChart?.clear()
    return
  }
  const dates = data.map(d => d.date)

  renderLineChart(dates, data)
  renderBarChart(dates, data)
  renderPieChart(data)
}

function ensureChart(instance, chartRef) {
  if (!chartRef.value) return null
  if (instance && !instance.getDom?.()?.isConnected) {
    instance.dispose()
    instance = null
  }
  return instance || echarts.init(chartRef.value)
}

function renderLineChart(dates, data) {
  lineChart = ensureChart(lineChart, lineChartRef)
  if (!lineChart) return
  lineChart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: dates },
    yAxis: { type: 'value', name: '平均得分' },
    series: [{
      type: 'line',
      data: data.map(d => d.avgScore),
      smooth: true,
      areaStyle: { opacity: 0.15 },
      markLine: {
        data: [{ type: 'average', name: '均值' }],
        label: { formatter: '均值 {c}' },
      },
    }],
    grid: { left: 50, right: 20, bottom: 30, top: 20 },
  })
  lineChart.resize()
}

function renderBarChart(dates, data) {
  barChart = ensureChart(barChart, barChartRef)
  if (!barChart) return
  barChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['正面', '中性', '负面'] },
    xAxis: { type: 'category', data: dates },
    yAxis: { type: 'value', name: '帖数' },
    series: [
      { name: '正面', type: 'bar', stack: 'sentiment', data: data.map(d => d.positive), itemStyle: { color: '#67c23a' } },
      { name: '中性', type: 'bar', stack: 'sentiment', data: data.map(d => d.neutral), itemStyle: { color: '#909399' } },
      { name: '负面', type: 'bar', stack: 'sentiment', data: data.map(d => d.negative), itemStyle: { color: '#f56c6c' } },
    ],
    grid: { left: 40, right: 20, bottom: 30, top: 40 },
  })
  barChart.resize()
}

function renderPieChart(data) {
  if (!pieChartRef.value) return
  const totalPositive = data.reduce((s, d) => s + d.positive, 0)
  const totalNeutral = data.reduce((s, d) => s + d.neutral, 0)
  const totalNegative = data.reduce((s, d) => s + d.negative, 0)
  pieChart = ensureChart(pieChart, pieChartRef)
  if (!pieChart) return
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    series: [{
      type: 'pie',
      radius: ['35%', '65%'],
      data: [
        { name: '正面', value: totalPositive, itemStyle: { color: '#67c23a' } },
        { name: '中性', value: totalNeutral, itemStyle: { color: '#909399' } },
        { name: '负面', value: totalNegative, itemStyle: { color: '#f56c6c' } },
      ],
      label: { formatter: '{b}\n{d}%' },
    }],
  })
  pieChart.resize()
}

const debouncedResize = debounce(() => {
  lineChart?.resize()
  barChart?.resize()
  pieChart?.resize()
}, 200)

onMounted(async () => {
  window.addEventListener('resize', debouncedResize)
  await loadCodes()
  await loadData()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', debouncedResize)
  debouncedResize.cancel()
  lineChart?.dispose()
  barChart?.dispose()
  pieChart?.dispose()
})
</script>

<style scoped>
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 18px;
  gap: 16px;
  flex-wrap: wrap;
}

.eyebrow {
  display: inline-block;
  padding: 6px 12px;
  border-radius: 999px;
  background: linear-gradient(90deg, rgba(37, 99, 235, 0.14), rgba(56, 189, 248, 0.16));
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.08em;
}

.page-title {
  margin: 14px 0 10px;
  font-size: 36px;
  font-weight: 800;
  line-height: 1.1;
  color: #0f172a;
}

.page-desc {
  margin: 0;
  color: #475569;
  line-height: 1.8;
  font-size: 15px;
}

.loading-state {
  margin-top: 24px;
}

.empty-state {
  margin: 24px 0;
  border-radius: 18px;
  background: #fff;
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.06);
}

.query-card {
  margin-bottom: 16px;
  border: none;
  border-radius: 20px;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
  box-shadow: 0 18px 36px rgba(15, 23, 42, 0.08);
}

.query-form {
  display: flex;
  flex-wrap: wrap;
  gap: 12px 16px;
}

.query-form :deep(.el-form-item) {
  margin-right: 0;
}

.code-input {
  width: 340px;
}

.stock-select {
  width: 280px;
}

.days-select {
  width: 160px;
}

.stat-row {
  margin-bottom: 16px;
}

.stat-card {
  border: none;
  border-radius: 16px;
  text-align: center;
}

.stat-label {
  color: #7b8494;
  font-size: 13px;
  margin-bottom: 8px;
}

.stat-value {
  font-size: 28px;
  font-weight: 800;
}

.chart-card {
  margin-bottom: 16px;
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}

.chart-header {
  display: flex;
  align-items: center;
}

.chart-title {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.chart-container {
  width: 100%;
  height: 300px;
}

@media (max-width: 768px) {
  .page-title {
    font-size: 24px;
  }
  .stat-value {
    font-size: 22px;
  }
  .chart-container {
    height: 240px;
  }

  .query-card :deep(.el-form-item) {
    display: flex;
    margin-right: 0;
    width: 100%;
  }

  .code-input,
  .stock-select,
  .days-select {
    width: 100%;
  }
}
</style>
