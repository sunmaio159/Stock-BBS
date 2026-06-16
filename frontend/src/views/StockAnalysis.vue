<template>
  <div class="stock-analysis-page">
    <el-card class="search-card">
      <div class="search-row">
        <el-input v-model="stockCode" placeholder="输入股票代码，如 300863" class="code-input" @keyup.enter="search" />
        <el-button type="primary" @click="search" :loading="loading">分析</el-button>
      </div>
    </el-card>

    <div v-if="error" class="error-wrap">
      <el-alert :title="error" type="error" show-icon closable />
    </div>

    <template v-if="quote">
      <!-- 基本信息 -->
      <el-card class="info-card">
        <div class="info-header">
          <h2>{{ quote.stockName || stockCode }}</h2>
          <span class="code-tag">{{ stockCode }}</span>
          <span :class="['price', changeClass]">{{ quote.price }}</span>
          <span :class="['change', changeClass]">{{ quote.changePct }}%</span>
        </div>
        <el-row :gutter="12" class="stat-row">
          <el-col :span="6"><div class="stat"><label>成交量</label><span>{{ formatNum(quote.volume) }}</span></div></el-col>
          <el-col :span="6"><div class="stat"><label>成交额</label><span>{{ formatAmount(quote.amount) }}</span></div></el-col>
          <el-col :span="6"><div class="stat"><label>换手率</label><span>{{ quote.turnover }}%</span></div></el-col>
          <el-col :span="6"><div class="stat"><label>更新时间</label><span>{{ quote.quoteTime || '-' }}</span></div></el-col>
        </el-row>
      </el-card>

      <!-- K线图 -->
      <el-card class="kline-card" v-if="klines.length">
        <template #header><span>日K线走势（近60日）</span></template>
        <div ref="klineChartRef" class="chart-container"></div>
      </el-card>
    </template>

    <el-empty v-if="!loading && !quote && !error" description="输入股票代码开始分析" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, watch } from 'vue'
import { getQuote, getKline } from '../api/market'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts'

const stockCode = ref('')
const loading = ref(false)
const error = ref('')
const quote = ref(null)
const klines = ref([])
const klineChartRef = ref(null)
let chart = null

const changeClass = computed(() => {
  const pct = parseFloat(quote.value?.changePct)
  if (pct > 0) return 'up'
  if (pct < 0) return 'down'
  return ''
})

function formatNum(v) {
  if (!v) return '-'
  const n = Number(v)
  if (n >= 1e8) return (n / 1e8).toFixed(2) + '亿'
  if (n >= 1e4) return (n / 1e4).toFixed(2) + '万'
  return n.toLocaleString()
}

function formatAmount(v) {
  if (!v) return '-'
  const n = Number(v)
  if (n >= 1e8) return (n / 1e8).toFixed(2) + '亿'
  if (n >= 1e4) return (n / 1e4).toFixed(2) + '万'
  return n.toLocaleString()
}

async function search() {
  const code = stockCode.value.trim()
  if (!code) return
  loading.value = true
  error.value = ''
  quote.value = null
  klines.value = []
  try {
    const [q, k] = await Promise.all([getQuote(code), getKline(code, 60)])
    quote.value = q
    klines.value = k || []
    await nextTick()
    renderChart()
  } catch (e) {
    error.value = e.message || '获取数据失败'
  } finally {
    loading.value = false
  }
}

function renderChart() {
  if (!klineChartRef.value || !klines.value.length) return
  if (chart) chart.dispose()
  chart = echarts.init(klineChartRef.value)
  const dates = klines.value.map(k => k.tradeDate).reverse()
  const prices = klines.value.map(k => Number(k.close)).reverse()
  const volumes = klines.value.map(k => Number(k.volume || 0)).reverse()
  chart.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'cross' } },
    grid: [{ left: '5%', right: '5%', top: 50, height: '55%' }, { left: '5%', right: '5%', top: '75%', height: '15%' }],
    xAxis: [{ type: 'category', data: dates, axisLabel: { rotate: 45, fontSize: 10 } }, { type: 'category', gridIndex: 1, data: dates, show: false }],
    yAxis: [{ type: 'value', scale: true }, { type: 'value', gridIndex: 1 }],
    series: [
      { type: 'line', data: prices, smooth: true, lineStyle: { width: 2 }, areaStyle: { opacity: 0.15 } },
      { type: 'bar', xAxisIndex: 1, yAxisIndex: 1, data: volumes, itemStyle: { color: '#5470c6' } }
    ]
  })
}

onMounted(() => { window.addEventListener('resize', () => chart?.resize()) })
watch(klines, () => nextTick(renderChart))
</script>

<style scoped>
.stock-analysis-page { max-width: 1000px; margin: 0 auto; }
.search-card { margin-bottom: 16px; }
.search-row { display: flex; gap: 12px; align-items: center; }
.code-input { flex: 1; max-width: 300px; }
.info-card { margin-bottom: 16px; }
.info-header { display: flex; align-items: baseline; gap: 12px; margin-bottom: 12px; }
.info-header h2 { margin: 0; font-size: 22px; }
.code-tag { color: #999; font-size: 13px; }
.price { font-size: 28px; font-weight: 700; margin-left: auto; }
.change { font-size: 16px; font-weight: 600; }
.up { color: #f56c6c; }
.down { color: #67c23a; }
.stat-row { margin-top: 8px; }
.stat { text-align: center; padding: 8px; background: #f5f7fa; border-radius: 8px; }
.stat label { display: block; font-size: 12px; color: #999; }
.stat span { font-size: 16px; font-weight: 700; }
.kline-card { margin-bottom: 16px; }
.chart-container { width: 100%; height: 400px; }
.error-wrap { margin-bottom: 16px; }
</style>
