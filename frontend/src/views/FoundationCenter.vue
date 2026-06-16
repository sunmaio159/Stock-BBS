<template>
  <div class="foundation-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Foundation</div>
        <h1 class="page-title">平台地基中心</h1>
        <p class="page-desc">按建设建议-2 补齐多源数据、交易日历、元数据、补数备份和 Agent 模板管理的本地 MVP。</p>
      </div>
      <div class="actions">
        <el-button type="primary" :loading="loading" @click="reload">刷新</el-button>
        <el-button :loading="calendarLoading" @click="runCalendarSync">同步日历</el-button>
        <el-button :loading="backupLoading" @click="createBackup">记录备份</el-button>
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
          <template #header><span class="card-title">多源数据接入</span></template>
          <el-table v-loading="loading" :data="sources" empty-text="暂无数据源">
            <el-table-column prop="sourceName" label="名称" min-width="150" show-overflow-tooltip />
            <el-table-column prop="sourceType" label="类型" width="110" />
            <el-table-column prop="lastStatus" label="状态" width="110" />
            <el-table-column label="操作" width="130">
              <template #default="{ row }">
                <el-button size="small" link type="primary" @click="runSourceTest(row.id)">测试</el-button>
                <el-button size="small" link @click="toggleSource(row)">{{ row.enabled === 1 ? '停用' : '启用' }}</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">交易日历</span></template>
          <div class="today-box">
            <strong>今日：{{ today.tradeDate || '-' }}</strong>
            <el-tag :type="Number(today.tradeDay) === 1 ? 'success' : 'info'">{{ Number(today.tradeDay) === 1 ? '交易日' : '非交易日' }}</el-tag>
          </div>
          <el-table :data="tradeDays" size="small" empty-text="暂无交易日历">
            <el-table-column prop="tradeDate" label="日期" />
            <el-table-column label="是否交易" width="100">
              <template #default="{ row }">{{ Number(row.tradeDay) === 1 ? '是' : '否' }}</template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">元数据与数据字典</span></template>
          <el-table :data="metadataTables" size="small" empty-text="暂无元数据">
            <el-table-column prop="tableName" label="表名" min-width="160" />
            <el-table-column prop="domain" label="域" width="100" />
            <el-table-column prop="qualityLevel" label="质量" width="80" />
            <el-table-column prop="tableComment" label="说明" min-width="180" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">指标口径与 Agent 模板</span></template>
          <div class="tag-list">
            <el-tag v-for="indicator in indicators" :key="indicator.indicatorCode">{{ indicator.indicatorName }}</el-tag>
          </div>
          <el-table :data="agentTemplates" size="small" empty-text="暂无 Agent 模板">
            <el-table-column prop="templateName" label="模板" min-width="160" />
            <el-table-column prop="templateType" label="类型" width="120" />
            <el-table-column prop="enabled" label="启用" width="80" />
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="section-row">
      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header>
            <div class="card-header">
              <span class="card-title">补数与重算</span>
              <div>
                <el-button size="small" @click="createBackfill">创建补数</el-button>
                <el-button size="small" @click="createRecalc">创建重算</el-button>
              </div>
            </div>
          </template>
          <el-table :data="qualityIssues" size="small" empty-text="暂无质量问题">
            <el-table-column prop="ruleName" label="规则" min-width="150" show-overflow-tooltip />
            <el-table-column prop="targetCode" label="对象" width="100" />
            <el-table-column prop="status" label="状态" width="90" />
            <el-table-column prop="message" label="说明" min-width="200" show-overflow-tooltip />
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="12">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">备份记录</span></template>
          <el-table :data="backups" size="small" empty-text="暂无备份记录">
            <el-table-column prop="backupCode" label="编码" min-width="150" show-overflow-tooltip />
            <el-table-column prop="status" label="状态" width="110" />
            <el-table-column prop="filePath" label="路径" min-width="200" show-overflow-tooltip />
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
  createBackfillTask,
  createRecalcTask,
  disableSource,
  enableSource,
  getAgentTemplates,
  getBackupRecords,
  getMetadataIndicators,
  getMetadataTables,
  getQualityIssues,
  getSourceHealth,
  getSources,
  getTodayCalendar,
  getTradeDays,
  runBackup,
  syncCalendar,
  testSource,
} from '../api/foundation'

const loading = ref(false)
const calendarLoading = ref(false)
const backupLoading = ref(false)
const sources = ref([])
const sourceHealth = ref([])
const today = ref({})
const tradeDays = ref([])
const metadataTables = ref([])
const indicators = ref([])
const qualityIssues = ref([])
const backups = ref([])
const agentTemplates = ref([])

onMounted(reload)

const summaryCards = computed(() => [
  { label: '数据源', value: sources.value.length, color: '#2563eb', hint: '多源配置' },
  { label: '健康分组', value: sourceHealth.value.length, color: '#16a34a', hint: '按类型汇总' },
  { label: '元数据表', value: metadataTables.value.length, color: '#7c3aed', hint: '数据字典' },
  { label: '备份记录', value: backups.value.length, color: '#d97706', hint: '本地备份计划' },
])

async function reload() {
  loading.value = true
  try {
    const [sourcesResult, healthResult, todayResult, daysResult, tablesResult, indicatorsResult, issuesResult, backupsResult, templatesResult] = await Promise.all([
      getSources(),
      getSourceHealth(),
      getTodayCalendar(),
      getTradeDays(20),
      getMetadataTables(),
      getMetadataIndicators(),
      getQualityIssues(20),
      getBackupRecords(20),
      getAgentTemplates(20),
    ])
    sources.value = sourcesResult
    sourceHealth.value = healthResult
    today.value = todayResult
    tradeDays.value = daysResult
    metadataTables.value = tablesResult
    indicators.value = indicatorsResult
    qualityIssues.value = issuesResult
    backups.value = backupsResult
    agentTemplates.value = templatesResult
  } finally {
    loading.value = false
  }
}

async function runSourceTest(id) {
  const result = await testSource(id)
  ElMessage.success(`数据源测试：${result.status}`)
  await reload()
}

async function toggleSource(row) {
  if (row.enabled === 1) await disableSource(row.id)
  else await enableSource(row.id)
  await reload()
}

async function runCalendarSync() {
  calendarLoading.value = true
  try {
    await syncCalendar()
    ElMessage.success('交易日历已同步')
    await reload()
  } finally {
    calendarLoading.value = false
  }
}

async function createBackfill() {
  const result = await createBackfillTask({ dataType: 'MARKET_KLINE', targetCode: '600519' })
  ElMessage.success(`补数任务已创建：${result.taskCode}`)
}

async function createRecalc() {
  const result = await createRecalcTask({ factorCode: 'total_score', targetCode: '600519' })
  ElMessage.success(`重算任务已创建：${result.taskCode}`)
}

async function createBackup() {
  backupLoading.value = true
  try {
    const result = await runBackup()
    ElMessage.success(`备份记录已创建：${result.backupCode}`)
    await reload()
  } finally {
    backupLoading.value = false
  }
}
</script>

<style scoped>
.page-header,
.card-header,
.today-box {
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
.summary-hint {
  color: #94a3b8;
  font-size: 12px;
}
.card-title {
  font-weight: 800;
  color: #0f172a;
}
.tag-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 12px;
}
</style>
