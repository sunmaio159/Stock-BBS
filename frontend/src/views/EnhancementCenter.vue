<template>
  <div class="enhancement-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Production Enhancement</div>
        <h1 class="page-title">增强中心</h1>
        <p class="page-desc">九项生产增强：多源 fallback、板块/产业链、资金异动/龙虎榜、事件抽取、因子体系、策略回测、Agent、搜索知识库、权限安全。</p>
      </div>
      <div class="actions">
        <el-input v-model="code" class="code-input" placeholder="股票/板块代码" clearable />
        <el-button type="primary" :loading="loading" @click="reload">刷新</el-button>
        <el-button :loading="fallbackLoading" @click="triggerFallback">fallback 演练</el-button>
        <el-button :loading="extracting" @click="triggerExtract">事件抽取</el-button>
        <el-button :loading="scoring" @click="triggerScore">事件评分</el-button>
        <el-button :loading="savingStrategy" @click="saveSampleStrategy">保存策略</el-button>
        <el-button :loading="building" @click="triggerRebuild">重建搜索索引</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">多源 Fallback</span></template>
          <div class="kv-box"><span>策略</span><strong>{{ fallbackPlan.primarySource || '-' }}</strong></div>
          <div class="kv-box"><span>备源</span><strong>{{ fallbackPlan.backupSource || '-' }}</strong></div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">板块/产业链图谱</span></template>
          <el-table :data="hotSectors" size="small" empty-text="暂无板块指标">
            <el-table-column prop="sectorName" label="板块" />
            <el-table-column prop="hotScore" label="热度" width="80" />
            <el-table-column prop="leaderStock" label="龙头" width="100" />
          </el-table>
          <div class="muted">题材轮动 {{ themeRotation.length }} 条</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">资金异动/龙虎榜/涨停</span></template>
          <div class="tag-list">
            <el-tag v-for="sig in capitalAbnormal" :key="sig.stockCode">{{ sig.stockCode }} {{ sig.signalType }}</el-tag>
          </div>
          <div class="muted">资金排行 {{ capitalRank.length }} 条 / 龙虎榜 {{ lhbRecords.length }} 条 / 涨停 {{ limitUpRecords.length }} 条</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">事件资讯/新闻</span></template>
          <el-timeline>
            <el-timeline-item v-for="event in latestEvents" :key="event.eventCode" :timestamp="formatTime(event.extractTime)">
              {{ event.eventTitle }}
            </el-timeline-item>
          </el-timeline>
          <div class="muted">最新新闻 {{ newsCount }} 条</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">因子体系升级</span></template>
          <div class="tag-list">
            <el-tag v-for="def in factorDefs" :key="def.factorCode">{{ def.factorCode }}:{{ def.factorName }}</el-tag>
          </div>
          <div class="muted">因子排名 {{ factorRanks.length }} 条 / IC {{ factorIc.length }} 条</div>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">策略定义与回测</span></template>
          <el-table :data="strategyList" size="small" empty-text="暂无策略">
            <el-table-column prop="strategyName" label="策略" min-width="150" />
            <el-table-column prop="status" label="状态" width="90" />
          </el-table>
          <div class="muted">权益曲线 {{ equityCurve.length }} 个点</div>
          <pre v-if="strategyList.length" class="json-preview">{{ strategyList[0].ruleJson }}</pre>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="6">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">Agent 执行日志</span></template>
          <el-table :data="runLogs" size="small" empty-text="暂无日志">
            <el-table-column prop="taskCode" label="任务" min-width="160" />
            <el-table-column prop="runStatus" label="状态" width="90" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="6">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">全文搜索/趋势</span></template>
          <div class="tag-list">
            <el-tag v-for="trend in searchTrends" :key="trend.keyword">{{ trend.keyword }} {{ trend.hotScore }}</el-tag>
          </div>
          <div class="muted">搜索结果 {{ searchResults.length }} 条</div>
          <el-table :data="searchResults.slice(0, 3)" size="small" empty-text="暂无搜索结果">
            <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="6">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">知识库</span></template>
          <el-table :data="knowledgeChunks" size="small" empty-text="暂无切片">
            <el-table-column prop="chunkText" label="片段" min-width="200" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="6">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">权限与安全</span></template>
          <div class="tag-list">
            <el-tag v-for="role in roles" :key="role.roleCode">{{ role.roleName }}</el-tag>
          </div>
          <div class="muted">角色 {{ roles.length }} / 权限 {{ permissions.length }} / 审计日志 {{ auditLogs.length }} / 密钥 {{ secrets.length }}</div>
          <el-table :data="permissions.slice(0, 4)" size="small" empty-text="暂无权限">
            <el-table-column prop="permissionCode" label="权限" min-width="180" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">回测权益曲线</span></template>
          <el-table :data="equityCurve.slice(0, 10)" size="small" empty-text="暂无曲线数据">
            <el-table-column prop="tradeDate" label="日期" width="120" />
            <el-table-column prop="equity" label="净值" width="120" />
            <el-table-column prop="drawdown" label="回撤" width="120" />
          </el-table>
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">回测结果对比</span></template>
          <el-table :data="compareResults" size="small" empty-text="暂无对比结果">
            <el-table-column prop="taskCode" label="任务" min-width="160" />
            <el-table-column prop="equity" label="最新净值" width="120" />
            <el-table-column prop="drawdown" label="回撤" width="120" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  compareBacktests,
  evaluateFactor,
  extractEvents,
  getAgentRunLogs,
  getCapitalAbnormal,
  getCapitalRank,
  getFactorDefinitions,
  getFactorIc,
  getFactorRanks,
  getFallbackPlan,
  getHotSectors,
  getLatestEvents,
  getLatestNews,
  getLhbDaily,
  getLimitUpToday,
  getAdminAuditLogs,
  getPermissions,
  getRoles,
  getSearchTrends,
  getSecrets,
  getStrategies,
  saveStrategy,
  getThemeRotation,
  getEquityCurve,
  knowledgeQuery,
  searchDocuments,
  rebuildSearch,
  runFallback,
  scoreEvents,
} from '../api/enhancement'
import { formatTime } from '../utils/format'
import { DEFAULT_STOCK_CODE } from '../constants'

const code = ref(DEFAULT_STOCK_CODE)
const loading = ref(false)
const fallbackLoading = ref(false)
const extracting = ref(false)
const scoring = ref(false)
const savingStrategy = ref(false)
const building = ref(false)
const fallbackPlan = ref({})
const hotSectors = ref([])
const themeRotation = ref([])
const capitalRank = ref([])
const capitalAbnormal = ref([])
const lhbRecords = ref([])
const limitUpRecords = ref([])
const latestEvents = ref([])
const newsCount = ref(0)
const factorDefs = ref([])
const factorRanks = ref([])
const factorIc = ref([])
const strategyList = ref([])
const equityCurve = ref([])
const compareResults = ref([])
const runLogs = ref([])
const searchTrends = ref([])
const searchResults = ref([])
const knowledgeChunks = ref([])
const roles = ref([])
const permissions = ref([])
const auditLogs = ref([])
const secrets = ref([])

onMounted(reload)

async function reload() {
  loading.value = true
  try {
    // Sequential calls to avoid overwhelming the backend
    fallbackPlan.value = await getFallbackPlan('MARKET_QUOTE')
    hotSectors.value = await getHotSectors(20)
    capitalAbnormal.value = await getCapitalAbnormal(20)
    capitalRank.value = await getCapitalRank(20)
    lhbRecords.value = await getLhbDaily(20)
    limitUpRecords.value = await getLimitUpToday(20)
    latestEvents.value = await getLatestEvents(20)
    const news = await getLatestNews(20)
    newsCount.value = Array.isArray(news) ? news.length : 0
    factorDefs.value = await getFactorDefinitions(50)
    factorRanks.value = await getFactorRanks('total_score', 20)
    factorIc.value = await getFactorIc('total_score', 20)
    strategyList.value = await getStrategies(20)
    equityCurve.value = await getEquityCurve('BT_HOT_TREND_SAMPLE', 50)
    compareResults.value = await compareBacktests(['BT_HOT_TREND_SAMPLE', 'LOCAL_EDITOR_SAMPLE'])
    runLogs.value = await getAgentRunLogs(20)
    searchTrends.value = await getSearchTrends(20)
    searchResults.value = await searchDocuments('茅台', 20)
    knowledgeChunks.value = await knowledgeQuery('茅台', 20)
    roles.value = await getRoles()
    permissions.value = await getPermissions()
    auditLogs.value = await getAdminAuditLogs(20)
    secrets.value = await getSecrets(20)
    themeRotation.value = await getThemeRotation(20)
  } finally {
    loading.value = false
  }
}

async function triggerFallback() {
  fallbackLoading.value = true
  try {
    const result = await runFallback({ businessType: 'MARKET_QUOTE', code: code.value })
    ElMessage.success(`fallback 完成：${result.selectedSource}`)
    await reload()
  } finally {
    fallbackLoading.value = false
  }
}

async function triggerExtract() {
  extracting.value = true
  try {
    await extractEvents()
    ElMessage.success('事件抽取完成')
    await reload()
  } finally {
    extracting.value = false
  }
}

async function triggerScore() {
  scoring.value = true
  try {
    await scoreEvents()
    await evaluateFactor('total_score')
    ElMessage.success('事件评分与因子评估完成')
    await reload()
  } finally {
    scoring.value = false
  }
}

async function saveSampleStrategy() {
  savingStrategy.value = true
  try {
    await saveStrategy({
      strategyCode: 'LOCAL_EDITOR_SAMPLE',
      strategyName: '本地样例策略',
      ruleJson: JSON.stringify({ buy: ['total_score>=60'], sell: ['risk_score>=80'], fee: 0.0003 })
    })
    ElMessage.success('样例策略已保存')
    await reload()
  } finally {
    savingStrategy.value = false
  }
}

async function triggerRebuild() {
  building.value = true
  try {
    await rebuildSearch()
    ElMessage.success('搜索索引已重建')
    await reload()
  } finally {
    building.value = false
  }
}
</script>

<style scoped>
.page-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; margin-bottom: 18px; }
.actions { display: flex; gap: 10px; flex-wrap: wrap; }
.code-input { width: 150px; }
.section-row { margin-bottom: 16px; }
.panel-card { border: none; border-radius: 18px; box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08); }
.card-title { font-weight: 800; color: #0f172a; }
.kv-box, .tag-list { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; margin-bottom: 8px; }
.kv-box span { color: #64748b; font-size: 13px; }
.muted { color: #94a3b8; font-size: 12px; }
.json-preview { white-space: pre-wrap; word-break: break-word; padding: 10px; border-radius: 12px; background: #f8fbff; color: #334155; font-size: 12px; margin-top: 10px; }
</style>
