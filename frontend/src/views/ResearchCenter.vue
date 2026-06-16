<template>
  <div class="research-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Research</div>
        <h1 class="page-title">投研中心</h1>
        <p class="page-desc">集中展示财务基本面、资金流、事件资讯、舆情主题、回测、Agent 报告和用户审计 MVP。</p>
      </div>
      <div class="actions">
        <el-input v-model="code" class="code-input" placeholder="股票代码" clearable />
        <el-button type="primary" :loading="loading" @click="reload">刷新</el-button>
        <el-button :loading="reporting" @click="generateReport">生成报告</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="summary-row">
      <el-col :xs="12" :md="6" v-for="item in summaryCards" :key="item.label">
        <el-card class="summary-card" shadow="hover">
          <div class="summary-label">{{ item.label }}</div>
          <div class="summary-value" :style="{ color: item.color }">{{ item.value }}</div>
          <div class="summary-hint">{{ item.hint }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">财务基本面</span></template>
          <div class="kv-grid">
            <div><span>营收</span><strong>{{ formatMoney(finance.revenue) }}</strong></div>
            <div><span>净利润</span><strong>{{ formatMoney(finance.netProfit) }}</strong></div>
            <div><span>ROE</span><strong>{{ formatPercent(finance.roe) }}</strong></div>
            <div><span>PE/PB</span><strong>{{ formatNumber(finance.pe) }} / {{ formatNumber(finance.pb) }}</strong></div>
          </div>
          <p class="muted">{{ finance.summary || '暂无财务摘要' }}</p>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">资金流模块</span></template>
          <div class="kv-grid">
            <div><span>主力净流入</span><strong>{{ formatMoney(capital.mainNetInflow) }}</strong></div>
            <div><span>超大单</span><strong>{{ formatMoney(capital.superLargeNetInflow) }}</strong></div>
            <div><span>北向持仓</span><strong>{{ formatMoney(capital.northboundHolding) }}</strong></div>
            <div><span>资金评分</span><strong>{{ formatNumber(capital.flowScore) }}</strong></div>
          </div>
          <p class="muted">{{ capital.summary || '暂无资金摘要' }}</p>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">事件资讯中心</span></template>
          <el-timeline>
            <el-timeline-item v-for="event in events" :key="event.eventCode" :timestamp="formatTime(event.eventTime)">
              <strong>{{ event.eventTitle }}</strong>
              <div class="muted">{{ event.eventSummary }}</div>
            </el-timeline-item>
          </el-timeline>
          <el-empty v-if="!events.length" description="暂无事件" />
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header>
            <div class="card-header">
              <span class="card-title">舆情 NLP 升级</span>
              <el-button size="small" :loading="reanalyzing" @click="reanalyze">重新分析</el-button>
            </div>
          </template>
          <div class="tag-list">
            <el-tag v-for="topic in topics" :key="topic.topicName" :type="topic.sentimentLabel === 'POSITIVE' ? 'success' : topic.sentimentLabel === 'NEGATIVE' ? 'danger' : 'info'">
              {{ topic.topicName }} · {{ topic.sentimentLabel }} · {{ formatNumber(topic.hotScore) }}
            </el-tag>
          </div>
          <p class="muted">{{ bullBear.summary || '暂无多空观点' }}</p>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header>
            <div class="card-header">
              <span class="card-title">回测中心</span>
              <el-button size="small" :loading="backtesting" @click="runSampleBacktest">运行样例</el-button>
            </div>
          </template>
          <el-table :data="backtests" size="small" empty-text="暂无回测任务">
            <el-table-column prop="strategyName" label="策略" min-width="150" show-overflow-tooltip />
            <el-table-column prop="totalReturn" label="收益" width="90">
              <template #default="{ row }">{{ formatPct(row.totalReturn) }}</template>
            </el-table-column>
            <el-table-column prop="maxDrawdown" label="回撤" width="90">
              <template #default="{ row }">{{ formatPct(row.maxDrawdown) }}</template>
            </el-table-column>
            <el-table-column prop="status" label="状态" width="100" />
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">Agent 报告中心</span></template>
          <el-table :data="reports" size="small" empty-text="暂无报告">
            <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
            <el-table-column prop="reportType" label="类型" width="120" />
            <el-table-column prop="status" label="状态" width="110" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="panel-card section-row" shadow="hover">
      <template #header><span class="card-title">用户权限与审计</span></template>
      <el-row :gutter="16">
        <el-col :xs="24" :lg="8">
          <div class="audit-box">
            <div class="summary-label">当前用户</div>
            <div class="metric-value">{{ currentUser.displayName || currentUser.username || '-' }}</div>
            <div class="muted">{{ currentUser.roleName || 'ADMIN' }} · {{ currentUser.status || 'ACTIVE' }}</div>
          </div>
        </el-col>
        <el-col :xs="24" :lg="16">
          <el-table :data="logs" size="small" empty-text="暂无审计日志">
            <el-table-column prop="operationType" label="操作" min-width="150" />
            <el-table-column prop="detail" label="详情" min-width="240" show-overflow-tooltip />
            <el-table-column prop="operationTime" label="时间" width="170">
              <template #default="{ row }">{{ formatTime(row.operationTime) }}</template>
            </el-table-column>
          </el-table>
        </el-col>
      </el-row>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  generateStockReport,
  getBacktestTasks,
  getBullBear,
  getCapitalFlow,
  getEventsTimeline,
  getFinanceSummary,
  getOpinionTopics,
  getAdminLogs,
  getAgentReports,
  reanalyzeSentiment,
  runBacktest,
} from '../api/research'
import { getCurrentUser } from '../api/auth'
import { formatNumber, formatMoney, formatTime, formatPct } from '../utils/format'
import { DEFAULT_STOCK_CODE } from '../constants'

const code = ref(DEFAULT_STOCK_CODE)
const loading = ref(false)
const reporting = ref(false)
const reanalyzing = ref(false)
const backtesting = ref(false)
const finance = ref({})
const capital = ref({})
const events = ref([])
const topics = ref([])
const bullBear = ref({})
const backtests = ref([])
const reports = ref([])
const currentUser = ref({})
const logs = ref([])

onMounted(reload)

const summaryCards = computed(() => [
  { label: '财务 ROE', value: formatPct(finance.value.roe), color: '#2563eb', hint: '基本面质量' },
  { label: '资金评分', value: formatNumber(capital.value.flowScore), color: '#16a34a', hint: '主力/北向/融资' },
  { label: '事件数', value: events.value.length, color: '#d97706', hint: '新闻公告时间线' },
  { label: '报告数', value: reports.value.length, color: '#7c3aed', hint: 'Agent 自动报告' },
])

async function reload() {
  loading.value = true
  try {
    const stockCode = code.value || '600519'
    const [financeResult, capitalResult, eventsResult, topicsResult, bullBearResult, backtestResult, reportResult, userResult, logsResult] = await Promise.all([
      getFinanceSummary(stockCode),
      getCapitalFlow(stockCode),
      getEventsTimeline(stockCode, 10),
      getOpinionTopics(stockCode),
      getBullBear(stockCode),
      getBacktestTasks(10),
      getAgentReports(stockCode, 10),
      getCurrentUser(),
      getAdminLogs(10),
    ])
    finance.value = financeResult
    capital.value = capitalResult
    events.value = eventsResult
    topics.value = topicsResult
    bullBear.value = bullBearResult
    backtests.value = backtestResult
    reports.value = reportResult
    currentUser.value = userResult
    logs.value = logsResult
  } finally {
    loading.value = false
  }
}

async function generateReport() {
  reporting.value = true
  try {
    const result = await generateStockReport(code.value || '600519')
    ElMessage.success(`报告生成完成：${result.reportCode}`)
    await reload()
  } finally {
    reporting.value = false
  }
}

async function reanalyze() {
  reanalyzing.value = true
  try {
    await reanalyzeSentiment(code.value || '600519')
    ElMessage.success('舆情主题已重新分析')
    await reload()
  } finally {
    reanalyzing.value = false
  }
}

async function runSampleBacktest() {
  backtesting.value = true
  try {
    const result = await runBacktest({ strategyCode: 'HOT_TREND', strategyName: '热度趋势共振' })
    ElMessage.success(`回测任务已创建：${result.taskCode}`)
    await reload()
  } finally {
    backtesting.value = false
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
.code-input {
  width: 160px;
}
.summary-row,
.section-row {
  margin-bottom: 16px;
}
.summary-card,
.panel-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}
.summary-card {
  text-align: center;
}
.summary-label {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 8px;
}
.summary-value,
.metric-value {
  font-size: 24px;
  font-weight: 900;
  color: #0f172a;
}
.summary-hint,
.muted {
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.6;
}
.card-title {
  font-weight: 800;
  color: #0f172a;
}
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.kv-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}
.kv-grid > div,
.audit-box {
  padding: 12px;
  border-radius: 14px;
  background: #f8fbff;
}
.kv-grid span {
  display: block;
  color: #64748b;
  font-size: 12px;
  margin-bottom: 6px;
}
.kv-grid strong {
  color: #0f172a;
  font-size: 18px;
}
.tag-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
</style>
