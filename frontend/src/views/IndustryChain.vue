<template>
  <div class="page">
    <div class="page-header">
      <h2>产业链图谱</h2>
      <p class="subtitle">可视化产业链上下游关系，发现投资机会</p>
    </div>

    <el-card class="filter-card">
      <el-row :gutter="16" align="middle">
        <el-col :span="8">
          <el-select v-model="selectedTheme" placeholder="选择产业链" @change="fetchData">
            <el-option label="新能源车产业链" value="new_energy_vehicle" />
            <el-option label="半导体产业链" value="semiconductor" />
            <el-option label="光伏产业链" value="photovoltaic" />
            <el-option label="人工智能产业链" value="artificial_intelligence" />
          </el-select>
        </el-col>
        <el-col :span="8">
          <el-input v-model="searchText" placeholder="搜索公司..." clearable @input="highlightNode" />
        </el-col>
        <el-col :span="8">
          <el-button type="primary" :loading="loading" @click="fetchData">刷新数据</el-button>
        </el-col>
      </el-row>
    </el-card>

    <el-card class="chart-card" v-loading="loading">
      <div ref="chartRef" class="chart-container"></div>
    </el-card>

    <el-card class="legend-card">
      <h4>图例说明</h4>
      <el-row :gutter="8">
        <el-col v-for="item in legendItems" :key="item.label" :span="6">
          <span class="legend-dot" :style="{ background: item.color }"></span>
          {{ item.label }}
        </el-col>
      </el-row>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="450px">
      <el-descriptions v-if="dialogData" :column="1" border size="small">
        <el-descriptions-item label="节点名称">{{ dialogData.nodeName }}</el-descriptions-item>
        <el-descriptions-item label="层级">{{ 'L' + (dialogData.nodeLevel || '-') }}</el-descriptions-item>
        <el-descriptions-item label="描述">{{ dialogData.description || '暂无描述' }}</el-descriptions-item>
        <el-descriptions-item v-if="dialogData.marketCap" label="市值">{{ formatAmount(dialogData.marketCap) }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import echarts from '@/utils/echarts'
import { industryChain as getIndustryChainApi } from '@/api/enhancement'

const chartRef = ref(null)
const loading = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('')
const dialogData = ref(null)

const selectedTheme = ref('new_energy_vehicle')
const searchText = ref('')
let highlightTimer = null

const legendItems = [
  { label: '上游原材料', color: '#3b82f6' },
  { label: '中游制造', color: '#f59e0b' },
  { label: '下游应用', color: '#10b981' },
  { label: '设备/服务', color: '#8b5cf6' },
]

let chartInstance = null

const levelColors = { 1: '#3b82f6', 2: '#f59e0b', 3: '#10b981', 4: '#8b5cf6' }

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
    const data = await getIndustryChainApi(selectedTheme.value)
    await nextTick()
    renderChart(data || [])
  } catch (e) {
    ElMessage.warning('获取产业链数据失败，显示演示数据')
    console.error('Failed to fetch industry chain data', e)
    // Render demo data if API returns nothing
    renderChart(generateDemoData())
  } finally {
    loading.value = false
  }
}

function generateDemoData() {
  const themes = {
    new_energy_vehicle: [
      { nodeCode: '1', nodeName: '锂矿资源', nodeLevel: 1, description: '碳酸锂、氢氧化锂开采' },
      { nodeCode: '2', nodeName: '钴镍材料', nodeLevel: 1, description: '三元前驱体原料' },
      { nodeCode: '3', nodeName: '正极材料', nodeLevel: 2, description: '磷酸铁锂、三元材料' },
      { nodeCode: '4', nodeName: '负极材料', nodeLevel: 2, description: '石墨、硅碳负极' },
      { nodeCode: '5', nodeName: '电解液', nodeLevel: 2, description: '六氟磷酸锂' },
      { nodeCode: '6', nodeName: '隔膜', nodeLevel: 2, description: '锂电池隔膜' },
      { nodeCode: '7', nodeName: '电芯制造', nodeLevel: 3, description: '动力电池电芯' },
      { nodeCode: '8', nodeName: '电池Pack', nodeLevel: 3, description: '电池模组封装' },
      { nodeCode: '9', nodeName: '整车制造', nodeLevel: 4, description: '新能源汽车整车' },
      { nodeCode: '10', nodeName: '充电设施', nodeLevel: 4, description: '充电桩、换电站' },
    ],
  }

  const nodes = (themes[selectedTheme.value] || themes.new_energy_vehicle).map(n => ({
    ...n,
    symbolSize: 40 + (4 - (n.nodeLevel || 1)) * 12,
  }))

  // Generate edges between adjacent levels
  const edges = []
  const levelGroups = {}
  nodes.forEach(n => {
    levelGroups[n.nodeLevel] = levelGroups[n.nodeLevel] || []
    levelGroups[n.nodeLevel].push(n)
  })
  const levels = Object.keys(levelGroups).sort()
  for (let i = 0; i < levels.length - 1; i++) {
    const upper = levelGroups[levels[i]]
    const lower = levelGroups[levels[i + 1]]
    upper.forEach(u => {
      lower.forEach(l => {
        edges.push({ source: u.nodeCode, target: l.nodeCode })
      })
    })
  }

  return { nodes, edges }
}

function renderChart(data) {
  if (!chartRef.value) return
  if (!chartInstance) {
    chartInstance = echarts.init(chartRef.value)
    chartInstance.on('click', (params) => {
      if (params.dataType === 'node' && params.data) {
        dialogTitle.value = params.data.nodeName
        dialogData.value = params.data
        dialogVisible.value = true
      }
    })
  }

  const nodes = (data.nodes || data).map((node, idx) => {
    const level = Number(node.nodeLevel) || 1
    // Deterministic offset within level: use a hash of the node name for consistency
    const nameHash = hashCode(node.nodeName || String(idx))
    const sameLevelCount = (data.nodes || data).filter(n => Number(n.nodeLevel) === level).length
    const sameLevelIdx = (data.nodes || data).slice(0, idx).filter(n => Number(n.nodeLevel) === level).length
    const levelOffset = ((nameHash % 100) / 100 - 0.5) * 40 * (sameLevelCount > 1 ? 1 : 0)
    return {
      id: node.nodeCode || '' + idx,
      name: node.nodeName,
      symbolSize: 40 + (4 - level) * 12,
      itemStyle: { color: levelColors[level] || '#64748b' },
      label: { show: true, fontSize: 12, fontWeight: 'bold' },
      ...node,
      x: (level - 1) * 280 + levelOffset,
      y: 100 + sameLevelIdx * 80,
    }
  })

  const links = (data.edges || []).map(e => ({
    source: e.source,
    target: e.target,
    lineStyle: { color: '#cbd5e1', width: 1.5, curveness: 0.15 }
  }))

  // If no edges from data, chain nodes by level
  if (links.length === 0 && nodes.length > 0) {
    const levelGroups = {}
    nodes.forEach(n => {
      const l = Number(n.nodeLevel) || 1
      levelGroups[l] = levelGroups[l] || []
      levelGroups[l].push(n)
    })
    const levels = Object.keys(levelGroups).sort()
    for (let i = 0; i < levels.length - 1; i++) {
      const upper = levelGroups[levels[i]]
      const lower = levelGroups[levels[i + 1]]
      upper.forEach(u => {
        lower.forEach(l => {
          links.push({ source: u.id, target: l.id, lineStyle: { color: '#cbd5e1', width: 1.5, curveness: 0.15 } })
        })
      })
    }
  }

  const option = {
    tooltip: {
      formatter: (params) => {
        if (params.dataType === 'node') {
          const d = params.data
          return `<b>${d.name || d.nodeName}</b><br/>层级: L${d.nodeLevel || '-'}<br/>${d.description || ''}`
        }
        return ''
      }
    },
    series: [{
      type: 'graph',
      layout: 'force',
      force: { repulsion: 250, edgeLength: [120, 280], gravity: 0.15 },
      roam: true,
      draggable: true,
      data: nodes,
      links: links,
      emphasis: { focus: 'adjacency', lineStyle: { width: 4 } }
    }]
  }

  chartInstance.setOption(option, true)
}

function highlightNode() {
  clearTimeout(highlightTimer)
  highlightTimer = setTimeout(() => {
    if (!chartInstance || !searchText.value) {
      chartInstance?.dispatchAction({ type: 'downplay' })
      return
    }
    const keyword = searchText.value.toLowerCase()
    const option = chartInstance.getOption()
    const nodes = option.series?.[0]?.data || []
    nodes.forEach(n => {
      const name = (n.name || '').toLowerCase()
      if (name.includes(keyword)) {
        chartInstance.dispatchAction({ type: 'highlight', name: n.name })
      }
    })
  }, 300)
}

function formatAmount(val) {
  const n = Number(val)
  if (n >= 1e8) return (n / 1e8).toFixed(2) + '亿'
  if (n >= 1e4) return (n / 1e4).toFixed(2) + '万'
  return n?.toFixed(0) || '-'
}

// Simple deterministic hash for consistent node positioning
function hashCode(str) {
  let hash = 0
  for (let i = 0; i < str.length; i++) {
    const char = str.charCodeAt(i)
    hash = ((hash << 5) - hash) + char
    hash |= 0
  }
  return Math.abs(hash)
}
</script>

<style scoped>
.page { max-width: 1280px; margin: 0 auto; }
.page-header { margin-bottom: 20px; }
.page-header h2 { font-size: 24px; font-weight: 800; margin: 0; }
.subtitle { color: #64748b; margin-top: 4px; font-size: 14px; }
.filter-card { margin-bottom: 16px; }
.chart-card { min-height: 560px; }
.chart-container { width: 100%; height: 520px; }
.legend-card { margin-top: 16px; }
.legend-card h4 { margin: 0 0 12px; font-size: 14px; color: #475569; }
.legend-dot { display: inline-block; width: 12px; height: 12px; border-radius: 50%; margin-right: 6px; vertical-align: middle; }
</style>
