<template>
  <div class="stock-pool-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Stock Pool</div>
        <h1 class="page-title">股票池与自选</h1>
        <p class="page-desc">维护股票主数据，管理默认自选池，为行情和画像提供统一入口。</p>
      </div>
      <el-button type="primary" @click="seedStocks">导入示例股票</el-button>
      <el-button @click="showImportDialog = true">自定义导入</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="15">
        <el-card class="panel-card" shadow="hover">
          <template #header>
            <div class="card-header">
              <span>股票主数据</span>
              <el-input v-model="keyword" clearable placeholder="代码/名称/行业" class="search-input" @keyup.enter="loadStocks" />
              <el-button :loading="loading" @click="loadStocks">搜索</el-button>
            </div>
          </template>
          <el-table v-loading="loading" :data="stocks" empty-text="暂无股票，请先导入" style="width: 100%">
            <el-table-column prop="stockCode" label="代码" width="110" />
            <el-table-column prop="stockName" label="名称" width="140" />
            <el-table-column prop="exchange" label="交易所" width="90" />
            <el-table-column prop="industry" label="行业" min-width="140" show-overflow-tooltip />
            <el-table-column prop="status" label="状态" width="100">
              <template #default="{ row }"><el-tag size="small">{{ row.status || 'NORMAL' }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button size="small" type="primary" link @click="addToWatchlist(row.stockCode)">加入自选</el-button>
                <el-popconfirm title="确定删除该股票？" @confirm="handleDelete(row)">
                  <template #reference>
                    <el-button size="small" type="danger" link>删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="9">
        <el-card class="panel-card" shadow="hover">
          <template #header><span>自选分组</span></template>
          <el-empty v-if="!watchlists.length" description="暂无自选分组" />
          <div v-else class="watchlist" v-for="group in watchlists" :key="group.id">
            <div class="watchlist-title">
              <strong>{{ group.groupName }}</strong>
              <span>{{ group.itemCount || 0 }} 只</span>
            </div>
            <div class="watchlist-tags">
              <el-tag
                v-for="code in splitCodes(group.stockCodes)"
                :key="code"
                closable
                @close="removeFromWatchlist(group.id, code)"
              >{{ code }}</el-tag>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-dialog v-model="showImportDialog" title="自定义导入股票" width="500px">
      <el-input
        v-model="importText"
        type="textarea"
        :rows="6"
        placeholder="输入股票代码，用逗号/换行分隔，如：&#10;600519&#10;000858&#10;300750,000001"
      />
      <p class="import-hint">仅需输入股票代码，名称和行业会自动从后端匹配。</p>
      <template #footer>
        <el-button @click="showImportDialog = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="handleCustomImport">导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { addWatchlistItem, deleteStock, deleteWatchlistItem, getWatchlists, importStocks, searchStocks } from '../api/stock'

const keyword = ref('')
const stocks = ref([])
const watchlists = ref([])
const loading = ref(false)
const showImportDialog = ref(false)
const importText = ref('')
const importing = ref(false)

const sampleStocks = [
  { stockCode: '600519', stockName: '贵州茅台', market: 'A_SHARE', exchange: 'SH', industry: '白酒', status: 'NORMAL' },
  { stockCode: '000858', stockName: '五粮液', market: 'A_SHARE', exchange: 'SZ', industry: '白酒', status: 'NORMAL' },
  { stockCode: '601318', stockName: '中国平安', market: 'A_SHARE', exchange: 'SH', industry: '保险', status: 'NORMAL' },
  { stockCode: '000001', stockName: '平安银行', market: 'A_SHARE', exchange: 'SZ', industry: '银行', status: 'NORMAL' },
  { stockCode: '300750', stockName: '宁德时代', market: 'A_SHARE', exchange: 'SZ', industry: '电池', status: 'NORMAL' },
]

onMounted(async () => {
  await Promise.all([loadStocks(), loadWatchlists()])
})

async function loadStocks() {
  loading.value = true
  try {
    stocks.value = await searchStocks(keyword.value, 100)
  } finally {
    loading.value = false
  }
}

async function loadWatchlists() {
  watchlists.value = await getWatchlists().catch(() => [])
}

async function seedStocks() {
  const result = await importStocks(sampleStocks)
  ElMessage.success(`已导入/更新 ${result.saved || 0} 只股票`)
  await loadStocks()
}

async function addToWatchlist(code) {
  const groupId = watchlists.value[0]?.id || 1
  await addWatchlistItem(groupId, code)
  ElMessage.success(`已加入自选：${code}`)
  await loadWatchlists()
}

async function removeFromWatchlist(groupId, code) {
  await deleteWatchlistItem(groupId, code)
  ElMessage.success(`已移除：${code}`)
  await loadWatchlists()
}

async function handleDelete(row) {
  await deleteStock(row.stockCode)
  ElMessage.success(`已删除：${row.stockCode} ${row.stockName}`)
  await loadStocks()
  await loadWatchlists()
}

async function handleCustomImport() {
  const codes = importText.value
    .split(/[,，\n\r]+/)
    .map(c => c.trim())
    .filter(Boolean)
  if (!codes.length) {
    ElMessage.warning('请输入股票代码')
    return
  }
  importing.value = true
  try {
    const stocks = codes.map(code => ({
      stockCode: code,
      market: 'A_SHARE',
      status: 'NORMAL'
    }))
    const result = await importStocks(stocks)
    ElMessage.success(`已导入 ${result.saved || 0} 只股票`)
    showImportDialog.value = false
    importText.value = ''
    await loadStocks()
  } finally {
    importing.value = false
  }
}

function splitCodes(value) {
  return value ? String(value).split(',').filter(Boolean) : []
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
.panel-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}
.card-header {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  font-weight: 800;
}
.search-input {
  width: 240px;
  margin-left: auto;
}
.watchlist {
  padding: 12px;
  border-radius: 14px;
  background: #f8fbff;
  margin-bottom: 12px;
}
.watchlist-title {
  display: flex;
  justify-content: space-between;
  color: #0f172a;
  margin-bottom: 10px;
}
.watchlist-title span {
  color: #64748b;
  font-size: 13px;
}
.watchlist-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}.import-hint {
  color: #64748b;
  font-size: 13px;
  margin-top: 8px;
}
</style>
