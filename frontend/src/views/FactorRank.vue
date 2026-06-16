<template>
  <div class="factor-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Factor</div>
        <h1 class="page-title">指标排行</h1>
        <p class="page-desc">基于日 K 和实时行情计算趋势、量能、波动与综合评分。</p>
      </div>
      <div class="actions">
        <el-select v-model="selectedFactor" class="factor-select" @change="loadRank">
          <el-option v-for="item in factorOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <el-input v-model="codesText" clearable placeholder="可选：600519,000858" class="codes-input" />
        <el-button type="primary" :loading="calculating" @click="calculateFactors">计算因子</el-button>
        <el-button :loading="loading" @click="loadRank">刷新</el-button>
      </div>
    </div>

    <el-card class="panel-card" shadow="hover">
      <el-table v-loading="loading" :data="rows" empty-text="暂无因子数据，请先采集日K并计算因子" style="width: 100%">
        <el-table-column type="index" label="#" width="60" />
        <el-table-column prop="stockCode" label="代码" width="110" />
        <el-table-column prop="stockName" label="名称" width="140" />
        <el-table-column prop="industry" label="行业" width="120" show-overflow-tooltip />
        <el-table-column prop="tradeDate" label="交易日" width="120" />
        <el-table-column prop="closePrice" label="收盘" width="90" align="right" />
        <el-table-column label="涨跌幅" width="100" align="right">
          <template #default="{ row }"><span :class="changeClass(row.changePct)">{{ formatPct(row.changePct) }}</span></template>
        </el-table-column>
        <el-table-column prop="ma5" label="MA5" width="90" align="right" />
        <el-table-column prop="ma10" label="MA10" width="90" align="right" />
        <el-table-column prop="ma20" label="MA20" width="90" align="right" />
        <el-table-column label="量比" width="90" align="right">
          <template #default="{ row }">{{ formatNumber(row.volumeRatio) }}</template>
        </el-table-column>
        <el-table-column label="波动率" width="100" align="right">
          <template #default="{ row }">{{ formatPct(row.volatility20) }}</template>
        </el-table-column>
        <el-table-column label="综合分" width="110" align="right">
          <template #default="{ row }"><strong>{{ formatNumber(row.totalScore) }}</strong></template>
        </el-table-column>
        <el-table-column prop="scoreReason" label="评分原因" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-popconfirm title="确定删除该股票的因子数据？" @confirm="handleDelete(row)">
              <template #reference>
                <el-button size="small" type="danger" link>删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { calculateDailyFactors, getFactorRank } from '../api/factor'
import { deleteStock } from '../api/stock'
import { formatPct, formatNumber, changeClass } from '../utils/format'

const factorOptions = [
  { label: '综合评分', value: 'total_score' },
  { label: '趋势分', value: 'trend_score' },
  { label: '热度分', value: 'heat_score' },
  { label: '低风险', value: 'risk_score' },
  { label: '涨跌幅', value: 'change_pct' },
  { label: '量比', value: 'volume_ratio' },
  { label: '成交额', value: 'amount' },
  { label: '波动率', value: 'volatility20' },
]

const selectedFactor = ref('total_score')
const codesText = ref('')
const rows = ref([])
const loading = ref(false)
const calculating = ref(false)

onMounted(loadRank)

async function loadRank() {
  loading.value = true
  try {
    rows.value = await getFactorRank(selectedFactor.value, '', 100)
  } finally {
    loading.value = false
  }
}

async function calculateFactors() {
  calculating.value = true
  try {
    const codes = codesText.value.split(',').map(code => code.trim()).filter(Boolean)
    const result = await calculateDailyFactors(codes)
    ElMessage.success(`计算完成：${result.calculated || 0} 只，跳过 ${result.skipped?.length || 0} 只`)
    await loadRank()
  } finally {
    calculating.value = false
  }
}

async function handleDelete(row) {
  try {
    await deleteStock(row.stockCode)
    ElMessage.success(`已删除：${row.stockName || row.stockCode}`)
    await loadRank()
  } catch (err) {
    ElMessage.error('删除失败')
  }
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
.actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.factor-select {
  width: 150px;
}
.codes-input {
  width: 250px;
}
.panel-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}
.up {
  color: #dc2626;
  font-weight: 800;
}
.down {
  color: #16a34a;
  font-weight: 800;
}
</style>
