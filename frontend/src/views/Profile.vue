<template>
  <div class="profile-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Profile</div>
        <h1 class="page-title">股票画像</h1>
        <p class="page-desc">聚合帖子、评论、热度、情绪和告警，形成单股舆情画像。</p>
      </div>
      <div class="header-actions">
        <el-select v-model="selectedCode" class="stock-select" placeholder="选择股票" @change="loadProfile">
          <el-option v-for="code in monitoredCodes" :key="code" :label="stockNames[code] || code" :value="code" />
        </el-select>
        <el-button type="primary" :loading="loading" @click="loadProfile">刷新画像</el-button>
      </div>
    </div>

    <el-alert v-if="error" type="error" :title="error" show-icon :closable="true" @close="error = ''" />

    <template v-if="profile">
      <el-card class="hero-card" shadow="hover">
        <div class="hero-main">
          <div>
            <div class="stock-name">{{ profile.stockName }} <span>{{ profile.stockCode }}</span></div>
            <div class="guba-name">{{ profile.gubaName }}</div>
          </div>
          <div class="hot-score">
            <span>热度指数</span>
            <strong>{{ formatNumber(profile.hotScore) }}</strong>
          </div>
        </div>
      </el-card>

      <el-row :gutter="16" class="stat-row">
        <el-col v-for="item in quoteStats" :key="item.label" :xs="12" :md="6">
          <el-card class="stat-card" shadow="hover">
            <div class="stat-label">{{ item.label }}</div>
            <div class="stat-value" :style="{ color: item.color }">{{ item.value }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16" class="stat-row">
        <el-col v-for="stat in stats" :key="stat.label" :xs="12" :md="6">
          <el-card class="stat-card" shadow="hover">
            <div class="stat-label">{{ stat.label }}</div>
            <div class="stat-value" :style="{ color: stat.color }">{{ stat.value }}</div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :xs="24">
          <el-card class="chart-card" shadow="hover">
            <template #header><span class="chart-title">日 K 收盘趋势</span></template>
            <div ref="klineChartRef" class="chart-container"></div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :xs="24" :lg="14">
          <el-card class="chart-card" shadow="hover">
            <template #header><span class="chart-title">近 7 天情绪趋势</span></template>
            <div ref="sentimentChartRef" class="chart-container"></div>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="10">
          <el-card class="chart-card" shadow="hover">
            <template #header><span class="chart-title">情绪分布</span></template>
            <div ref="pieChartRef" class="chart-container"></div>
          </el-card>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :xs="24" :lg="14">
          <el-card class="table-card" shadow="hover">
            <template #header><span class="chart-title">热门帖子</span></template>
            <el-table :data="profile.hotPosts || []" empty-text="暂无帖子">
              <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
              <el-table-column prop="commentCount" label="评论" width="90" align="center" />
              <el-table-column prop="readCount" label="阅读" width="90" align="center" />
              <el-table-column prop="publishTime" label="时间" width="180" />
            </el-table>
          </el-card>
        </el-col>
        <el-col :xs="24" :lg="10">
          <el-card class="table-card" shadow="hover">
            <template #header><span class="chart-title">未处理告警</span></template>
            <el-empty v-if="!(profile.alerts || []).length" description="暂无告警" />
            <div v-else class="alert-list">
              <div v-for="alert in profile.alerts" :key="alert.id" class="alert-item">
                <el-tag :type="severityType(alert.severity)" size="small">{{ alert.severity }}</el-tag>
                <div>
                  <div class="alert-title">{{ alert.title }}</div>
                  <div class="alert-message">{{ alert.message }}</div>
                </div>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>
    </template>

    <el-skeleton v-else-if="loading" :rows="6" animated />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import echarts from '../utils/echarts'
import { getMonitoredCodes } from '../api/board'
import { getStockProfile } from '../api/platform'
import { DEFAULT_STOCK_CODES } from '../constants'

const fallbackCodes = DEFAULT_STOCK_CODES
const monitoredCodes = ref([])
const stockNames = reactive({})
const selectedCode = ref('')
const profile = ref(null)
const loading = ref(false)
const error = ref('')
const sentimentChartRef = ref(null)
const pieChartRef = ref(null)
const klineChartRef = ref(null)
let sentimentChart = null
let pieChart = null
let klineChart = null

const quoteStats = computed(() => {
  const quote = profile.value?.quote || {}
  const changePct = Number(quote.changePct || 0)
  return [
    { label: '最新价', value: quote.price ?? '-', color: '#2563eb' },
    { label: '涨跌幅', value: formatPct(quote.changePct), color: changePct > 0 ? '#dc2626' : changePct < 0 ? '#16a34a' : '#64748b' },
    { label: '成交额', value: formatAmount(quote.amount), color: '#7c3aed' },
    { label: '换手率', value: formatPct(quote.turnover), color: '#d97706' },
  ]
})

const stats = computed(() => {
  const postStats = profile.value?.postStats || {}
  const sentiment = profile.value?.sentiment || {}
  const factor = profile.value?.factor || {}
  return [
    { label: '趋势分', value: formatNumber(factor.trendScore ?? 0), color: '#2563eb' },
    { label: '热度分', value: formatNumber(factor.heatScore ?? 0), color: '#d97706' },
    { label: '风险分', value: formatNumber(factor.riskScore ?? 0), color: '#dc2626' },
    { label: '未处理告警', value: profile.value?.openAlertCount ?? 0, color: (profile.value?.openAlertCount ?? 0) > 0 ? '#dc2626' : '#64748b' },
    { label: '总帖子数', value: postStats.totalPosts ?? 0, color: '#2563eb' },
    { label: '24h 新帖', value: postStats.postCount24h ?? 0, color: '#16a34a' },
    { label: '平均情绪', value: formatNumber(sentiment.avgScore ?? 0), color: (sentiment.avgScore ?? 0) >= 0 ? '#16a34a' : '#dc2626' },
    { label: '真实评论入库', value: postStats.storedComments ?? 0, color: '#0891b2' },
  ]
})

onMounted(async () => {
  await loadCodes()
  await loadProfile()
  window.addEventListener('resize', resizeCharts)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  sentimentChart?.dispose()
  pieChart?.dispose()
  klineChart?.dispose()
})

async function loadCodes() {
  try {
    const codeMap = await getMonitoredCodes()
    Object.assign(stockNames, codeMap || {})
    monitoredCodes.value = Object.keys(codeMap || {})
  } catch {
    monitoredCodes.value = fallbackCodes
  }
  selectedCode.value = monitoredCodes.value[0] || fallbackCodes[0]
}

async function loadProfile() {
  if (!selectedCode.value) return
  loading.value = true
  error.value = ''
  try {
    profile.value = await getStockProfile(selectedCode.value)
    await nextTick()
    renderCharts()
  } catch (err) {
    error.value = err?.response?.data?.message || err?.message || '加载股票画像失败'
    ElMessage.error(error.value)
  } finally {
    loading.value = false
  }
}

function renderCharts() {
  renderKlineChart()
  renderSentimentChart()
  renderPieChart()
}

function renderKlineChart() {
  if (!klineChartRef.value) return
  if (!klineChart) klineChart = echarts.init(klineChartRef.value)
  const data = [...(profile.value?.klineDays || [])].reverse()
  klineChart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: data.map(item => item.tradeDate) },
    yAxis: { type: 'value', scale: true, name: '收盘价' },
    series: [{
      type: 'line',
      smooth: true,
      areaStyle: { opacity: 0.08 },
      data: data.map(item => item.close),
      itemStyle: { color: '#2563eb' },
    }],
    grid: { left: 52, right: 20, top: 24, bottom: 32 },
  })
  klineChart.resize()
}

function renderSentimentChart() {
  if (!sentimentChartRef.value) return
  if (!sentimentChart) sentimentChart = echarts.init(sentimentChartRef.value)
  const data = profile.value?.sentimentHistory || []
  sentimentChart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: data.map(item => item.date) },
    yAxis: { type: 'value', name: '平均分' },
    series: [{ type: 'line', smooth: true, areaStyle: { opacity: 0.12 }, data: data.map(item => item.avgScore) }],
    grid: { left: 48, right: 20, top: 24, bottom: 32 },
  })
  sentimentChart.resize()
}

function renderPieChart() {
  if (!pieChartRef.value) return
  if (!pieChart) pieChart = echarts.init(pieChartRef.value)
  const sentiment = profile.value?.sentiment || {}
  pieChart.setOption({
    tooltip: { trigger: 'item' },
    series: [{
      type: 'pie',
      radius: ['38%', '68%'],
      data: [
        { name: '正面', value: sentiment.positive || 0, itemStyle: { color: '#16a34a' } },
        { name: '中性', value: sentiment.neutral || 0, itemStyle: { color: '#94a3b8' } },
        { name: '负面', value: sentiment.negative || 0, itemStyle: { color: '#dc2626' } },
      ],
    }],
  })
  pieChart.resize()
}

function resizeCharts() {
  sentimentChart?.resize()
  pieChart?.resize()
  klineChart?.resize()
}

function formatNumber(value) {
  return Number(value || 0).toFixed(2).replace(/\.00$/, '')
}

function formatPct(value) {
  if (value === null || value === undefined || value === '') return '-'
  return `${Number(value).toFixed(2)}%`
}

function formatAmount(value) {
  const number = Number(value || 0)
  if (!number) return '-'
  if (number >= 100000000) return `${(number / 100000000).toFixed(2)} 亿`
  if (number >= 10000) return `${(number / 10000).toFixed(2)} 万`
  return number.toFixed(0)
}

function severityType(severity) {
  if (severity === 'CRITICAL') return 'danger'
  if (severity === 'WARN') return 'warning'
  return 'info'
}
</script>

<style scoped>
.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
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
  color: #0f172a;
}

.page-desc {
  margin: 0;
  color: #475569;
  line-height: 1.8;
}

.header-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.stock-select {
  width: 240px;
}

.hero-card,
.stat-card,
.chart-card,
.table-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}

.hero-card {
  margin-bottom: 16px;
  background: linear-gradient(135deg, #0f172a, #1d4ed8);
  color: #fff;
}

.hero-main {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  flex-wrap: wrap;
}

.stock-name {
  font-size: 30px;
  font-weight: 900;
}

.stock-name span,
.guba-name,
.hot-score span {
  color: rgba(255, 255, 255, 0.74);
}

.hot-score {
  text-align: right;
}

.hot-score strong {
  display: block;
  margin-top: 6px;
  font-size: 38px;
}

.stat-row,
.chart-card,
.table-card {
  margin-bottom: 16px;
}

.stat-card {
  text-align: center;
}

.stat-label {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 8px;
}

.stat-value {
  font-size: 26px;
  font-weight: 900;
}

.chart-title {
  font-size: 16px;
  font-weight: 800;
  color: #0f172a;
}

.chart-container {
  height: 300px;
}

.alert-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.alert-item {
  display: flex;
  gap: 10px;
  padding: 12px;
  border-radius: 14px;
  background: #f8fbff;
}

.alert-title {
  font-weight: 800;
  color: #0f172a;
}

.alert-message {
  margin-top: 4px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}

@media (max-width: 768px) {
  .page-title {
    font-size: 24px;
  }
  .stock-select,
  .header-actions .el-button {
    width: 100%;
  }
  .hot-score {
    text-align: left;
  }
}
</style>
