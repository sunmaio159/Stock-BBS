<template>
  <div class="market-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Market</div>
        <h1 class="page-title">行情总览</h1>
        <p class="page-desc">监控股票实时行情 + 全市场成交额排行。</p>
      </div>
      <div class="actions">
        <el-input v-model="codesText" placeholder="600519,000858" clearable class="codes-input" />
        <el-button type="primary" :loading="collecting" @click="collectQuotes">采集行情</el-button>
        <el-button :loading="loading" @click="loadOverview">刷新</el-button>
      </div>
    </div>

    <!-- 监控股票行情 -->
    <el-card class="panel-card" shadow="hover" style="margin-bottom: 18px">
      <template #header><span class="card-title">监控股票行情</span></template>
      <el-table v-loading="loading" :data="monitorQuotes" empty-text="暂无监控股票，请先在系统设置中添加" style="width: 100%">
        <el-table-column prop="stockCode" label="代码" width="110" />
        <el-table-column prop="stockName" label="名称" width="140" />
        <el-table-column prop="price" label="最新价" width="110" align="right" />
        <el-table-column label="涨跌幅" width="110" align="right">
          <template #default="{ row }">
            <span :class="changeClass(row.changePct)">{{ formatPct(row.changePct) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="changeAmount" label="涨跌额" width="110" align="right" />
        <el-table-column label="成交额" width="130" align="right">
          <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="换手率" width="110" align="right">
          <template #default="{ row }">{{ formatPct(row.turnover) }}</template>
        </el-table-column>
        <el-table-column prop="industry" label="行业" min-width="120" show-overflow-tooltip />
        <el-table-column prop="quoteTime" label="行情时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.quoteTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-popconfirm title="确定删除该股票？" @confirm="handleDelete(row)">
              <template #reference>
                <el-button size="small" type="danger" link>删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 全市场排行 -->
    <el-card class="panel-card" shadow="hover">
      <template #header><span class="card-title">全市场成交额排行</span></template>
      <el-table v-loading="loading" :data="marketOverview" empty-text="暂无行情数据，请先采集" style="width: 100%">
        <el-table-column type="index" label="排名" width="70" />
        <el-table-column prop="stockCode" label="代码" width="110" />
        <el-table-column prop="stockName" label="名称" width="140" />
        <el-table-column prop="price" label="最新价" width="110" align="right" />
        <el-table-column label="涨跌幅" width="110" align="right">
          <template #default="{ row }">
            <span :class="changeClass(row.changePct)">{{ formatPct(row.changePct) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="成交额" width="130" align="right">
          <template #default="{ row }">{{ formatAmount(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="换手率" width="110" align="right">
          <template #default="{ row }">{{ formatPct(row.turnover) }}</template>
        </el-table-column>
        <el-table-column prop="industry" label="行业" min-width="120" show-overflow-tooltip />
        <el-table-column prop="quoteTime" label="行情时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.quoteTime) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { collectMarketQuotes, getMarketOverview, getQuotes } from '../api/market'
import { deleteStock } from '../api/stock'
import { getAllStockConfigs } from '../api/board'
import { changeClass, formatPct, formatAmount, formatTime } from '../utils/format'

const monitorQuotes = ref([])
const marketOverview = ref([])
const loading = ref(false)
const collecting = ref(false)
const codesText = ref('')

onMounted(loadOverview)

async function loadOverview() {
  loading.value = true
  try {
    // 全市场排行（不受监控列表影响）
    marketOverview.value = await getMarketOverview(100)

    // 监控股票行情
    const configs = await getAllStockConfigs(1)
    const codes = configs.map(c => c.stockCode).filter(Boolean)
    if (codes.length > 0) {
      codesText.value = codes.join(',')
      monitorQuotes.value = await getQuotes(codes)
    } else {
      monitorQuotes.value = []
    }
  } finally {
    loading.value = false
  }
}

async function collectQuotes() {
  collecting.value = true
  try {
    const codes = codesText.value.split(',').map(code => code.trim()).filter(Boolean)
    const result = await collectMarketQuotes(codes)
    ElMessage.success(`采集完成，保存 ${result.saved || 0} 条行情`)
    await loadOverview()
  } finally {
    collecting.value = false
  }
}

async function handleDelete(row) {
  try {
    await deleteStock(row.stockCode)
    ElMessage.success(`已删除：${row.stockName || row.stockCode}`)
    await loadOverview()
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
.codes-input {
  width: 260px;
}
.panel-card {
  border: 1px solid #e2e8f0;
  border-radius: 18px;
  background: #ffffff;
}
.card-title {
  font-weight: 700;
  font-size: 16px;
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
