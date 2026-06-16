<template>
  <div class="watchlist-container">
    <!-- 顶部操作栏 -->
    <div class="header-bar">
      <h2>自选股监控</h2>
      <div class="actions">
        <el-button type="primary" @click="showAddDialog = true">
          <el-icon><Plus /></el-icon> 添加自选股
        </el-button>
        <el-button @click="refreshQuotes" :loading="quotesLoading">
          <el-icon><Refresh /></el-icon> 刷新行情
        </el-button>
      </div>
    </div>

    <!-- 分组筛选 -->
    <div class="filter-bar">
      <el-radio-group v-model="currentGroup" @change="loadWatchlist">
        <el-radio-button label="">全部</el-radio-button>
        <el-radio-button v-for="g in groups" :key="g" :label="g">{{ g }}</el-radio-button>
      </el-radio-group>
    </div>

    <!-- 自选股列表 -->
    <el-table :data="watchlistData" v-loading="loading" stripe style="width: 100%">
      <el-table-column prop="stockCode" label="代码" width="100" />
      <el-table-column prop="stockName" label="名称" width="120" />
      <el-table-column prop="group" label="分组" width="100" />
      <el-table-column label="现价" width="100">
        <template #default="{ row }">
          <span :class="priceClass(row.changePct)">{{ row.price || '--' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="涨跌幅" width="100">
        <template #default="{ row }">
          <span :class="priceClass(row.changePct)">{{ formatPct(row.changePct) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="成交量" width="120">
        <template #default="{ row }">
          {{ formatVolume(row.volume) }}
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="150" />
      <el-table-column label="提醒" width="100">
        <template #default="{ row }">
          <el-tag v-if="row.alerts && row.alerts.length > 0" type="danger" size="small">
            {{ row.alerts.length }} 条
          </el-tag>
          <span v-else class="text-muted">--</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button size="small" @click="openSettings(row)">设置</el-button>
          <el-popconfirm title="确定删除该自选股？" @confirm="handleRemove(row.id)">
            <template #reference>
              <el-button size="small" type="danger">删除</el-button>
            </template>
          </el-popconfirm>
        </template>
      </el-table-column>
    </el-table>

    <!-- 提醒日志 -->
    <div class="alert-section" v-if="alerts.length > 0">
      <h3>最近提醒</h3>
      <el-timeline>
        <el-timeline-item
          v-for="alert in alerts"
          :key="alert.id"
          :timestamp="alert.created_at"
          :type="alert.is_read ? 'info' : 'warning'"
        >
          <div class="alert-item" @click="handleMarkRead(alert)">
            <el-tag size="small" :type="alertTypeTag(alert.alert_type)">{{ alertTypeLabel(alert.alert_type) }}</el-tag>
            <span :class="{ 'unread': !alert.is_read }">{{ alert.alert_message }}</span>
          </div>
        </el-timeline-item>
      </el-timeline>
    </div>

    <!-- 添加自选股弹窗 -->
    <el-dialog v-model="showAddDialog" title="添加自选股" width="400px">
      <el-form :model="addForm" label-width="80px">
        <el-form-item label="股票代码">
          <el-input v-model="addForm.stockCode" placeholder="如 600519" />
        </el-form-item>
        <el-form-item label="股票名称">
          <el-input v-model="addForm.stockName" placeholder="如 贵州茅台" />
        </el-form-item>
        <el-form-item label="分组">
          <el-input v-model="addForm.group" placeholder="默认" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddDialog = false">取消</el-button>
        <el-button type="primary" @click="handleAdd" :loading="addLoading">确定</el-button>
      </template>
    </el-dialog>

    <!-- 设置弹窗 -->
    <el-dialog v-model="showSettingsDialog" title="自选股设置" width="450px">
      <el-form :model="settingsForm" label-width="100px">
        <el-form-item label="价格上限">
          <el-input-number v-model="settingsForm.priceAlertHigh" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="价格下限">
          <el-input-number v-model="settingsForm.priceAlertLow" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="分组">
          <el-input v-model="settingsForm.groupName" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="settingsForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showSettingsDialog = false">取消</el-button>
        <el-button type="primary" @click="handleUpdateSettings">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  getWatchlist, addWatchlist, removeWatchlist, updateWatchlist,
  getWatchlistQuotes, getWatchlistAlerts, markAlertRead, getWatchlistGroups
} from '../api/watchlist'
import { getStoredUser } from '../utils/request'

const loading = ref(false)
const quotesLoading = ref(false)
const watchlistData = ref([])
const groups = ref([])
const currentGroup = ref('')
const alerts = ref([])

const showAddDialog = ref(false)
const addLoading = ref(false)
const addForm = ref({ stockCode: '', stockName: '', group: '默认' })

const showSettingsDialog = ref(false)
const settingsForm = ref({ id: null, priceAlertHigh: null, priceAlertLow: null, groupName: '', remark: '' })

const userId = ref(1)

onMounted(() => {
  const user = getStoredUser()
  if (user) userId.value = user.id || 1
  loadWatchlist()
  loadAlerts()
})

async function loadWatchlist() {
  loading.value = true
  try {
    const res = await getWatchlistQuotes()
    watchlistData.value = res.data?.data || []
    // 加载分组
    const groupRes = await getWatchlistGroups()
    groups.value = groupRes.data?.data || []
  } catch (e) {
    console.error('加载自选股失败', e)
  } finally {
    loading.value = false
  }
}

async function loadAlerts() {
  try {
    const res = await getWatchlistAlerts(20)
    alerts.value = res.data?.data || []
  } catch (e) {
    console.error('加载提醒失败', e)
  }
}

async function refreshQuotes() {
  quotesLoading.value = true
  try {
    const res = await getWatchlistQuotes()
    watchlistData.value = res.data?.data || []
    ElMessage.success('行情已刷新')
  } catch (e) {
    ElMessage.error('刷新失败')
  } finally {
    quotesLoading.value = false
  }
}

async function handleAdd() {
  if (!addForm.value.stockCode) {
    ElMessage.warning('请输入股票代码')
    return
  }
  addLoading.value = true
  try {
    await addWatchlist({
      userId: userId.value,
      stockCode: addForm.value.stockCode,
      stockName: addForm.value.stockName,
      group: addForm.value.group || '默认'
    })
    ElMessage.success('添加成功')
    showAddDialog.value = false
    addForm.value = { stockCode: '', stockName: '', group: '默认' }
    loadWatchlist()
  } catch (e) {
    ElMessage.error(e.response?.data?.message || '添加失败')
  } finally {
    addLoading.value = false
  }
}

async function handleRemove(id) {
  try {
    await removeWatchlist(id)
    ElMessage.success('已删除')
    loadWatchlist()
  } catch (e) {
    ElMessage.error('删除失败')
  }
}

function openSettings(row) {
  settingsForm.value = {
    id: row.id,
    priceAlertHigh: row.price_alert_high || null,
    priceAlertLow: row.price_alert_low || null,
    groupName: row.group || '',
    remark: row.remark || ''
  }
  showSettingsDialog.value = true
}

async function handleUpdateSettings() {
  try {
    await updateWatchlist(settingsForm.value.id, settingsForm.value)
    ElMessage.success('设置已保存')
    showSettingsDialog.value = false
    loadWatchlist()
  } catch (e) {
    ElMessage.error('保存失败')
  }
}

async function handleMarkRead(alert) {
  if (alert.is_read) return
  try {
    await markAlertRead(alert.id)
    alert.is_read = 1
  } catch (e) {
    console.error('标记已读失败', e)
  }
}

function priceClass(pct) {
  if (pct == null) return ''
  return pct > 0 ? 'price-up' : pct < 0 ? 'price-down' : ''
}

function formatPct(pct) {
  if (pct == null) return '--'
  const v = parseFloat(pct)
  return (v > 0 ? '+' : '') + v.toFixed(2) + '%'
}

function formatVolume(vol) {
  if (vol == null) return '--'
  if (vol >= 100000000) return (vol / 100000000).toFixed(2) + '亿'
  if (vol >= 10000) return (vol / 10000).toFixed(2) + '万'
  return vol.toString()
}

function alertTypeTag(type) {
  const map = { PRICE_HIGH: 'danger', PRICE_LOW: 'warning', SENTIMENT_CHANGE: 'info' }
  return map[type] || 'info'
}

function alertTypeLabel(type) {
  const map = { PRICE_HIGH: '突破上限', PRICE_LOW: '跌破下限', SENTIMENT_CHANGE: '舆情异动' }
  return map[type] || type
}
</script>

<style scoped>
.watchlist-container {
  padding: 20px;
}
.header-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}
.header-bar h2 {
  margin: 0;
  font-size: 20px;
}
.filter-bar {
  margin-bottom: 16px;
}
.price-up {
  color: #f56c6c;
  font-weight: bold;
}
.price-down {
  color: #67c23a;
  font-weight: bold;
}
.text-muted {
  color: #999;
}
.alert-section {
  margin-top: 32px;
}
.alert-section h3 {
  margin-bottom: 16px;
}
.alert-item {
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 8px;
}
.unread {
  font-weight: bold;
}
</style>
