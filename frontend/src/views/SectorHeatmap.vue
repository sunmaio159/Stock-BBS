<template>
  <div class="page">
    <div class="page-header">
      <h2>板块热力图</h2>
      <p class="subtitle">实时监控板块资金流向与涨跌分布</p>
    </div>

    <el-card class="filter-card">
      <el-row :gutter="16" align="middle">
        <el-col :span="8">
          <el-select v-model="timeRange" placeholder="时间范围" @change="fetchData">
            <el-option label="今日" value="today" />
            <el-option label="本周" value="week" />
            <el-option label="本月" value="month" />
          </el-select>
        </el-col>
        <el-col :span="8">
          <el-select v-model="sectorType" placeholder="板块类型" @change="fetchData">
            <el-option label="全部板块" value="" />
            <el-option label="概念板块" value="CONCEPT" />
            <el-option label="行业板块" value="INDUSTRY" />
            <el-option label="地域板块" value="REGION" />
          </el-select>
        </el-col>
        <el-col :span="8">
          <el-button type="primary" :loading="loading" @click="fetchData">刷新数据</el-button>
        </el-col>
      </el-row>
    </el-card>

    <el-card class="chart-card" v-loading="loading">
      <div ref="chartRef" class="chart-container"></div>
    </el-card>

    <el-dialog v-model="drawerVisible" :title="selectedSector?.sectorName" width="500px">
      <template v-if="selectedSector">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="涨跌幅">{{ selectedSector.changePct }}%</el-descriptions-item>
          <el-descriptions-item label="成交额">{{ formatAmount(selectedSector.amount) }}</el-descriptions-item>
          <el-descriptions-item label="热度评分">{{ selectedSector.hotScore }}</el-descriptions-item>
          <el-descriptions-item label="龙头股">{{ selectedSector.leaderStock || '-' }}</el-descriptions-item>
        </el-descriptions>
        <h4 style="margin-top: 16px">成分股 Top 5</h4>
        <el-table :data="sectorStocks" size="small" v-loading="stocksLoading" max-height="300">
          <el-table-column prop="stockCode" label="代码" width="90" />
          <el-table-column prop="stockName" label="名称" />
          <el-table-column prop="roleType" label="角色" width="80" />
        </el-table>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import echarts from '@/utils/echarts'
import { getHotSectors, getSectorStocks } from '@/api/enhancement'

const chartRef = ref(null)
const loading = ref(false)
const stocksLoading = ref(false)
const drawerVisible = ref(false)
const selectedSector = ref(null)
const sectorStocks = ref([])

const timeRange = ref('today')
const sectorType = ref('')

let chartInstance = null

onMounted(() => {
  fetchData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chartInstance?.dispose()
})

function handleResize() {
  chartInstance?.resize()
}

async function fetchData() {
  loading.value = true
  try {
    const data = await getHotSectors(50)
    await nextTick()
    renderChart(data || [])
  } catch (e) {
    ElMessage.error('获取板块数据失败')
    console.error('Failed to fetch sector data', e)
  } finally {
    loading.value = false
  }
}

async function loadSectorStocks(sectorCode) {
  stocksLoading.value = true
  try {
    const data = await getSectorStocks(sectorCode)
    sectorStocks.value = (data || []).slice(0, 5)
  } catch (e) {
    sectorStocks.value = []
  } finally {
    stocksLoading.value = false
  }
}

function renderChart(data) {
  if (!chartRef.value) return
  if (!chartInstance) {
    chartInstance = echarts.init(chartRef.value)
    chartInstance.on('click', (params) => {
      if (params.data) {
        selectedSector.value = {
          sectorName: params.name,
          changePct: params.data.changePct?.toFixed(2) || '0',
          amount: params.value || 0,
          hotScore: params.data.hotScore || 0,
          leaderStock: params.data.leaderStock || '-'
        }
        drawerVisible.value = true
        loadSectorStocks(params.data.sectorCode)
      }
    })
  }

  const treemapData = data.map(item => ({
    name: item.sectorName,
    value: Math.max(item.amount ? Number(item.amount) / 10000 : 1, 1),
    sectorCode: item.sectorCode,
    changePct: item.changePct ? Number(item.changePct) : 0,
    hotScore: item.hotScore ? Number(item.hotScore) : 0,
    leaderStock: item.leaderStock || ''
  }))

  const option = {
    tooltip: {
      formatter: (params) => {
        const d = params.data
        return `<b>${d.name}</b><br/>
          涨跌幅: ${d.changePct?.toFixed(2)}%<br/>
          成交额: ${(params.value * 10000).toFixed(0)}<br/>
          热度: ${d.hotScore}`
      }
    },
    series: [{
      type: 'treemap',
      data: treemapData,
      width: '100%',
      height: '100%',
      roam: false,
      nodeClick: 'link',
      breadcrumb: { show: false },
      label: {
        show: true,
        formatter: (params) => {
          const pct = params.data.changePct
          const sign = pct >= 0 ? '+' : ''
          return `{name|${params.name}}\n{symbol|${sign}${pct?.toFixed(2)}%}`
        },
        rich: {
          name: { fontSize: 13, fontWeight: 'bold', color: '#fff', textShadowColor: 'rgba(0,0,0,0.3)', textShadowBlur: 2 },
          symbol: { fontSize: 12, color: '#fff', textShadowColor: 'rgba(0,0,0,0.3)', textShadowBlur: 1 }
        }
      },
      upperLabel: { show: true, height: 30 },
      itemStyle: { borderColor: '#fff', borderWidth: 2 },
      levels: [{
        itemStyle: { borderWidth: 0, gapWidth: 3 },
        colorMappingBy: 'data.changePct',
        color: ['#ef4444', '#22c55e']
      }]
    }]
  }

  chartInstance.setOption(option, true)
}

function formatAmount(val) {
  const n = Number(val)
  if (n >= 1e8) return (n / 1e8).toFixed(2) + '亿'
  if (n >= 1e4) return (n / 1e4).toFixed(2) + '万'
  return n.toFixed(0)
}
</script>

<style scoped>
.page { max-width: 1280px; margin: 0 auto; }
.page-header { margin-bottom: 20px; }
.page-header h2 { font-size: 24px; font-weight: 800; margin: 0; }
.subtitle { color: #64748b; margin-top: 4px; font-size: 14px; }
.filter-card { margin-bottom: 16px; }
.chart-card { min-height: 520px; }
.chart-container { width: 100%; height: 480px; }
</style>
