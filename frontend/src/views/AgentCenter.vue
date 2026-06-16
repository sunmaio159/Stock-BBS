<template>
  <div class="agent-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Agent</div>
        <h1 class="page-title">Agent 自动分析中心</h1>
        <p class="page-desc">本地生成个股日报、自选复盘、任务运行和微信推送日志，为后续 LLM/Hermes 接入预留闭环。</p>
      </div>
      <div class="actions">
        <el-input v-model="code" class="code-input" placeholder="股票代码" clearable />
        <el-button type="primary" :loading="generating" @click="generateStock">生成个股日报</el-button>
        <el-button :loading="watchlistLoading" @click="generateWatchlist">自选复盘</el-button>
        <el-button :loading="pushing" @click="pushWechat">微信推送占位</el-button>
        <el-button :loading="loading" @click="reload">刷新</el-button>
      </div>
    </div>

    <el-alert class="mvp-alert" type="info" show-icon :closable="false" title="当前为本地 MVP：报告写入 agent_report，微信/企微推送仅写入 agent_push_log，不调用外部服务。" />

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
      <el-col :xs="24" :lg="10">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">Agent 任务</span></template>
          <el-table v-loading="loading" :data="tasks" empty-text="暂无 Agent 任务">
            <el-table-column prop="taskName" label="任务" min-width="150" show-overflow-tooltip />
            <el-table-column prop="taskType" label="类型" width="150" />
            <el-table-column prop="status" label="状态" width="100" />
            <el-table-column label="操作" width="90">
              <template #default="{ row }"><el-button size="small" link type="primary" :loading="runningTaskCode === row.taskCode" @click="runTask(row.taskCode)">运行</el-button></template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="14">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">最近报告</span></template>
          <el-table v-loading="loading" :data="reports" empty-text="暂无 Agent 报告">
            <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
            <el-table-column prop="reportType" label="类型" width="130" />
            <el-table-column prop="targetCode" label="目标" width="100" />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column prop="generateTime" label="生成时间" width="170">
              <template #default="{ row }">{{ formatTime(row.generateTime) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">报告内容预览</span></template>
          <div v-if="latestReport" class="report-preview">
            <h3>{{ latestReport.title }}</h3>
            <p class="muted">{{ latestReport.summary }}</p>
            <pre>{{ latestReport.contentMd || '暂无 Markdown 内容' }}</pre>
          </div>
          <el-empty v-else description="暂无报告内容" />
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">推送日志</span></template>
          <el-table v-loading="loading" :data="pushLogs" empty-text="暂无推送日志">
            <el-table-column prop="reportCode" label="报告" min-width="160" show-overflow-tooltip />
            <el-table-column prop="channel" label="渠道" width="100" />
            <el-table-column prop="pushStatus" label="状态" width="110" />
            <el-table-column prop="message" label="说明" min-width="220" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  generateStockReport,
  generateWatchlistReport,
  getAgentPushLogs,
  getAgentReports,
  getAgentTasks,
  pushWechatReport,
  runAgentTask,
} from '../api/research'
import { formatTime } from '../utils/format'
import { DEFAULT_STOCK_CODE } from '../constants'

const code = ref(DEFAULT_STOCK_CODE)
const loading = ref(false)
const generating = ref(false)
const watchlistLoading = ref(false)
const pushing = ref(false)
const tasks = ref([])
const reports = ref([])
const pushLogs = ref([])
const runningTaskCode = ref(null)

onMounted(reload)

const latestReport = computed(() => reports.value[0])
const summaryCards = computed(() => [
  { label: '任务数', value: tasks.value.length, color: '#2563eb', hint: 'agent_task' },
  { label: '报告数', value: reports.value.length, color: '#16a34a', hint: 'agent_report' },
  { label: '推送日志', value: pushLogs.value.length, color: '#d97706', hint: 'agent_push_log' },
  { label: '本地状态', value: 'MVP', color: '#7c3aed', hint: '无外部调用' },
])

async function reload() {
  loading.value = true
  try {
    const [taskResult, reportResult, pushResult] = await Promise.all([
      getAgentTasks(20),
      getAgentReports(code.value || '', 20),
      getAgentPushLogs(20),
    ])
    tasks.value = taskResult
    reports.value = reportResult
    pushLogs.value = pushResult
  } finally {
    loading.value = false
  }
}

async function generateStock() {
  generating.value = true
  try {
    const result = await generateStockReport(code.value || '600519')
    ElMessage.success(`个股日报已生成：${result.reportCode}`)
    await reload()
  } finally {
    generating.value = false
  }
}

async function generateWatchlist() {
  watchlistLoading.value = true
  try {
    const result = await generateWatchlistReport()
    ElMessage.success(`自选复盘已生成：${result.reportCode}`)
    await reload()
  } finally {
    watchlistLoading.value = false
  }
}

async function pushWechat() {
  pushing.value = true
  try {
    const result = await pushWechatReport(latestReport.value?.reportCode || '')
    ElMessage.success(`已记录推送日志：${result.status}`)
    await reload()
  } finally {
    pushing.value = false
  }
}

async function runTask(taskCode) {
  runningTaskCode.value = taskCode
  try {
    const result = await runAgentTask(taskCode)
    ElMessage.success(`任务运行完成：${result.status}`)
    await reload()
  } finally {
    runningTaskCode.value = null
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
  width: 150px;
}
.mvp-alert,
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
.summary-value {
  font-size: 24px;
  font-weight: 900;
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
.report-preview h3 {
  margin-top: 0;
}
.report-preview pre {
  white-space: pre-wrap;
  word-break: break-word;
  padding: 12px;
  border-radius: 12px;
  background: #f8fbff;
  color: #334155;
  line-height: 1.7;
}
</style>
