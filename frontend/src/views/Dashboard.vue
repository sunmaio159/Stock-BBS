<template>
  <div class="dashboard-page">
    <!-- 加载态 -->
    <div v-if="loading" class="loading-state">
      <el-skeleton :rows="3" animated />
    </div>

    <!-- 错误态 -->
    <el-alert
      v-else-if="error"
      type="error"
      :closable="true"
      :title="error"
      show-icon
      style="margin-bottom: 18px"
      @close="error = ''"
    />

    <template v-else>
      <div class="page-header">
        <div>
          <div class="eyebrow">Overview</div>
          <h1 class="page-title">监控总览</h1>
          <p class="page-desc">
            当前监控 {{ overviews.length }} 只股票，
            共 {{ totalPosts }} 篇帖子。
          </p>
        </div>
        <el-button @click="reload" :loading="refreshing">刷新</el-button>
      </div>

      <el-row :gutter="16">
        <el-col
          :xs="24" :sm="12" :lg="8"
          v-for="item in overviews"
          :key="item.stockCode"
        >
          <el-card class="overview-card" shadow="hover">
            <template #header>
              <div class="card-header">
                <div>
                  <div class="card-title">{{ item.stockName || item.stockCode }}</div>
                  <div class="card-code">{{ item.stockCode }}</div>
                </div>
                <el-button size="small" plain @click="crawl(item.stockCode)">
                  {{ crawlingCode === item.stockCode ? '采集中…' : '重新采集' }}
                </el-button>
              </div>
            </template>

            <div class="stat-grid">
              <div class="stat-item">
                <span class="stat-label">帖子总数</span>
                <strong class="stat-value">{{ item.total ?? 0 }}</strong>
              </div>
              <div class="stat-item">
                <span class="stat-label">最新发帖</span>
                <strong class="stat-value stat-text">
                  {{ item.latestPostTime && item.latestPostTime !== '无' ? item.latestPostTime : '暂无数据' }}
                </strong>
              </div>
              <div class="stat-item stat-item-full">
                <span class="stat-label">最近情感</span>
                <el-tag effect="light" round :type="getSentimentType(item.sentimentSummary)">
                  {{ item.sentimentSummary || '待分析' }}
                </el-tag>
              </div>
            </div>
          </el-card>
        </el-col>
      </el-row>

      <div v-if="overviews.length === 0" class="empty-state">
        <el-empty description="暂无监控股票，请在后台 sys_stock_config 添加配置" />
      </div>

      <!-- 最近采集记录 -->
      <el-card class="log-card" shadow="hover">
        <template #header>
          <div class="card-header">
            <span class="card-title">最近采集记录</span>
          </div>
        </template>
        <el-table v-loading="logLoading" :data="logs" style="width: 100%" empty-text="暂无记录" size="small">
          <el-table-column prop="collectTime" label="时间" min-width="160">
            <template #default="{ row }">{{ formatLogTime(row.collectTime) }}</template>
          </el-table-column>
          <el-table-column prop="stockCode" label="股票代码" width="120" />
          <el-table-column label="状态" width="80">
            <template #default="{ row }">
              <el-tag :type="row.collectStatus === 1 ? 'success' : 'danger'" size="small">
                {{ row.collectStatus === 1 ? '成功' : '失败' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="postCount" label="帖子数" width="80" />
          <el-table-column prop="collectMessage" label="消息" min-width="180" show-overflow-tooltip />
        </el-table>
      </el-card>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getCollectLogs, getOverview, crawlPosts, getAllStockConfigs, getOverviewBatch } from '../api/board'

const fallbackCodes = ['600519', '000858', '601318']
const overviews = ref([])
const loading = ref(false)
const refreshing = ref(false)
const crawlingCode = ref(null)
const error = ref('')
const logs = ref([])
const logLoading = ref(false)

const totalPosts = computed(() =>
  overviews.value.reduce((sum, item) => sum + (item.total || 0), 0)
)

async function loadAll(stockConfigs) {
  loading.value = true
  error.value = ''
  const configs = Array.isArray(stockConfigs) ? stockConfigs : []
  const configMap = Object.fromEntries(configs.map(config => [config.stockCode, config]))
  const codes = configs.length ? configs.map(config => config.stockCode) : fallbackCodes

  try {
    const results = await getOverviewBatch(codes).catch(err => {
      console.error('[dashboard] batch load failed', err)
      return null
    })

    if (Array.isArray(results) && results.length) {
      overviews.value = mergeOverviewWithConfigs(results, configMap, codes)
    } else {
      const fallback = await Promise.all(
        codes.map(code =>
          getOverview(code).catch(err => {
            console.error(`[dashboard] load ${code} failed`, err)
            return createEmptyOverview(code, configMap[code], '加载失败')
          })
        )
      )
      overviews.value = mergeOverviewWithConfigs(fallback, configMap, codes)
    }
  } catch (err) {
    error.value = err?.message || '加载监控总览失败'
    overviews.value = codes.map(code => createEmptyOverview(code, configMap[code]))
  } finally {
    loading.value = false
  }
}

async function getMonitorConfigs() {
  try {
    const configs = await getAllStockConfigs(1)
    return Array.isArray(configs) && configs.length
      ? configs
      : fallbackCodes.map(code => ({ stockCode: code, stockName: code, gubaName: `${code}吧` }))
  } catch {
    return fallbackCodes.map(code => ({ stockCode: code, stockName: code, gubaName: `${code}吧` }))
  }
}

function mergeOverviewWithConfigs(results, configMap, codes) {
  const overviewMap = Object.fromEntries((results || []).map(item => [item.stockCode, item]))
  return codes.map(code => {
    const config = configMap[code]
    const overview = overviewMap[code] || createEmptyOverview(code, config)
    return {
      ...overview,
      stockCode: code,
      stockName: overview.stockName || config?.stockName || code,
      gubaName: overview.gubaName || config?.gubaName || `${code}吧`,
    }
  })
}

function createEmptyOverview(code, config, sentimentSummary = '无数据') {
  return {
    stockCode: code,
    stockName: config?.stockName || code,
    gubaName: config?.gubaName || `${code}吧`,
    total: 0,
    latestPostTime: '无',
    sentimentSummary,
  }
}

async function loadLogs() {
  logLoading.value = true
  try {
    logs.value = await getCollectLogs(10)
  } catch {
    logs.value = []
  } finally {
    logLoading.value = false
  }
}

async function reload() {
  refreshing.value = true
  try {
    await loadAll(await getMonitorConfigs())
    await loadLogs()
  } finally {
    refreshing.value = false
  }
}

async function crawl(code) {
  crawlingCode.value = code
  try {
    const result = await crawlPosts({ codes: [code] })
    const saved = result.saved ?? 0
    const added = result.added ?? 0
    if (result.error) {
      ElMessage.error(result.error)
    } else if ((result.fetched ?? 0) === 0) {
      ElMessage.warning('采集完成，但接口和页面兜底都未解析到帖子，请确认股票代码或稍后重试')
    } else if (saved === 0 && (result.unchanged ?? 0) > 0) {
      ElMessage.info(`采集完成，抓到 ${result.fetched ?? 0} 条，已是最新数据`)
    } else {
      ElMessage.success(`采集完成，保存 ${saved} 条，新增 ${added} 条`)
    }
    const updated = await getOverview(code)
    const idx = overviews.value.findIndex(o => o.stockCode === code)
    if (idx >= 0) {
      overviews.value[idx] = updated
    }
    await loadLogs()
  } catch (err) {
    ElMessage.error(err?.response?.data?.message || '采集失败')
  } finally {
    crawlingCode.value = null
  }
}

function getSentimentType(summary) {
  if (!summary) return 'info'
  if (summary.includes('正') || summary.includes('利好') || summary.includes('上涨')) return 'success'
  if (summary.includes('负') || summary.includes('利空') || summary.includes('下跌')) return 'danger'
  return 'warning'
}

function formatLogTime(value) {
  if (!value) return ''
  return value.replace('T', ' ')
}

onMounted(async () => {
  await loadAll(await getCodes())
  await loadLogs()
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
.loading-state {
  margin-top: 24px;
}
.empty-state {
  text-align: center;
  margin-top: 60px;
}

.log-card {
  margin-top: 24px;
  border: none;
  border-radius: 20px;
  box-shadow: 0 18px 36px rgba(15, 23, 42, 0.08);
}

.card-header {
  display: flex;
  align-items: center;
}

.card-title {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}
</style>
