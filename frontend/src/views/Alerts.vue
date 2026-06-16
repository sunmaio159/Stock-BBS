<template>
  <div class="alerts-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Alerts</div>
        <h1 class="page-title">告警中心</h1>
        <p class="page-desc">扫描情绪、热度和采集状态，集中展示待处理风险。</p>
      </div>
      <div class="header-actions">
        <el-select v-model="status" class="status-select" @change="loadAlerts">
          <el-option label="未处理" value="OPEN" />
          <el-option label="全部" value="" />
        </el-select>
        <el-button type="primary" :loading="scanning" @click="handleScan">扫描告警</el-button>
        <el-button :loading="loading" @click="loadAll">刷新</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :md="6" v-for="item in summary" :key="item.label">
        <el-card class="stat-card" shadow="hover">
          <div class="stat-label">{{ item.label }}</div>
          <div class="stat-value" :style="{ color: item.color }">{{ item.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="table-card" shadow="hover">
      <template #header>
        <div class="card-header">
          <span class="chart-title">告警规则</span>
          <span class="muted">启停规则并调整阈值</span>
        </div>
      </template>
      <el-table v-loading="rulesLoading" :data="rules" empty-text="暂无规则，请先执行数据库迁移">
        <el-table-column label="启用" width="80">
          <template #default="{ row }">
            <el-switch :model-value="row.enabled === 1" @change="value => handleToggle(row, value)" />
          </template>
        </el-table-column>
        <el-table-column prop="ruleName" label="规则" min-width="160" />
        <el-table-column prop="severity" label="级别" width="110">
          <template #default="{ row }"><el-tag :type="severityType(row.severity)">{{ row.severity }}</el-tag></template>
        </el-table-column>
        <el-table-column label="条件" min-width="260">
          <template #default="{ row }">
            <div class="condition-list">
              <span v-for="condition in row.conditions" :key="condition.id" class="condition-item">
                {{ metricLabel(condition.metricCode) }} {{ condition.operator }}
                <el-input-number v-model="condition.thresholdValue" :step="condition.unit === 'ratio' ? 0.1 : 1" :precision="condition.unit === 'ratio' ? 2 : 0" size="small" controls-position="right" />
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="说明" min-width="220" show-overflow-tooltip />
        <el-table-column label="操作" width="100">
          <template #default="{ row }"><el-button type="primary" link @click="saveRule(row)">保存</el-button></template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card class="table-card" shadow="hover">
      <template #header>
        <div class="card-header">
          <span class="chart-title">告警列表</span>
          <span class="muted">{{ alerts.length }} 条</span>
        </div>
      </template>
      <el-table v-loading="loading" :data="alerts" empty-text="暂无告警">
        <el-table-column label="级别" width="100">
          <template #default="{ row }">
            <el-tag :type="severityType(row.severity)">{{ row.severity }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="stockName" label="股票" width="150">
          <template #default="{ row }">
            <strong>{{ row.stockName || row.stockCode }}</strong>
            <div class="muted">{{ row.stockCode }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="180" />
        <el-table-column label="规则" min-width="170">
          <template #default="{ row }">
            <div>{{ row.ruleCode || row.alertType }}</div>
            <div class="muted">{{ row.alertType }}</div>
          </template>
        </el-table-column>
        <el-table-column label="指标" min-width="180">
          <template #default="{ row }">
            <div>{{ metricLabel(row.metricCode) }}</div>
            <div class="muted">{{ formatMetric(row.metricValue, row.metricUnit) }} / {{ formatMetric(row.thresholdValue, row.metricUnit) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="message" label="说明" min-width="320" show-overflow-tooltip />
        <el-table-column prop="triggerCount" label="次数" width="80" align="center" />
        <el-table-column prop="lastTriggerTime" label="最近触发" width="180" />
      </el-table>
    </el-card>

    <el-card class="table-card" shadow="hover">
      <template #header><span class="chart-title">采集健康</span></template>
      <el-table :data="collectHealth" empty-text="暂无采集日志">
        <el-table-column prop="stockCode" label="股票代码" width="120" />
        <el-table-column prop="totalRuns" label="运行次数" width="110" align="center" />
        <el-table-column prop="successRuns" label="成功" width="90" align="center" />
        <el-table-column prop="failedRuns" label="失败" width="90" align="center" />
        <el-table-column prop="latestCollectTime" label="最近采集" width="180" />
        <el-table-column prop="latestMessage" label="最近消息" min-width="260" show-overflow-tooltip />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getAlertRules, getAlerts, getCollectHealth, scanAlerts, toggleAlertRule, updateAlertRule } from '../api/platform'

const alerts = ref([])
const collectHealth = ref([])
const rules = ref([])
const status = ref('OPEN')
const loading = ref(false)
const rulesLoading = ref(false)
const scanning = ref(false)

const summary = computed(() => {
  const critical = alerts.value.filter(item => item.severity === 'CRITICAL').length
  const warn = alerts.value.filter(item => item.severity === 'WARN').length
  const failedRuns = collectHealth.value.reduce((sum, item) => sum + Number(item.failedRuns || 0), 0)
  return [
    { label: '当前告警', value: alerts.value.length, color: '#2563eb' },
    { label: '严重告警', value: critical, color: '#dc2626' },
    { label: '风险提示', value: warn, color: '#d97706' },
    { label: '采集失败数', value: failedRuns, color: failedRuns > 0 ? '#dc2626' : '#64748b' },
  ]
})

onMounted(loadAll)

async function loadAll() {
  await Promise.all([loadAlerts(), loadCollectHealth(), loadRules()])
}

async function loadAlerts() {
  loading.value = true
  try {
    alerts.value = await getAlerts(status.value, 50)
  } catch (error) {
    ElMessage.error(error?.response?.data?.message || error?.message || '加载告警失败')
  } finally {
    loading.value = false
  }
}

async function loadCollectHealth() {
  try {
    collectHealth.value = await getCollectHealth(20)
  } catch (error) {
    ElMessage.error(error?.response?.data?.message || error?.message || '加载采集健康失败')
  }
}

async function loadRules() {
  rulesLoading.value = true
  try {
    rules.value = await getAlertRules()
  } catch (error) {
    ElMessage.error(error?.response?.data?.message || error?.message || '加载告警规则失败')
  } finally {
    rulesLoading.value = false
  }
}

async function handleToggle(rule, enabled) {
  const updated = await toggleAlertRule(rule.id, enabled)
  Object.assign(rule, updated)
  ElMessage.success(enabled ? '规则已启用' : '规则已停用')
}

async function saveRule(rule) {
  const updated = await updateAlertRule(rule.id, rule)
  Object.assign(rule, updated)
  ElMessage.success('规则已保存')
}

async function handleScan() {
  scanning.value = true
  try {
    const result = await scanAlerts()
    ElMessage.success(`扫描完成，新增 ${result.created ?? 0} 条，更新 ${result.updated ?? 0} 条`)
    await loadAll()
  } catch (error) {
    ElMessage.error(error?.response?.data?.message || error?.message || '扫描告警失败')
  } finally {
    scanning.value = false
  }
}

function severityType(severity) {
  if (severity === 'CRITICAL') return 'danger'
  if (severity === 'WARN') return 'warning'
  return 'info'
}

function metricLabel(metricCode) {
  const labels = {
    negative_ratio: '负面占比',
    post_spike_ratio: '帖子放大倍数',
    comment_spike_ratio: '评论放大倍数',
    failed_runs: '失败次数',
  }
  return labels[metricCode] || metricCode || '-'
}

function formatMetric(value, unit) {
  if (value === null || value === undefined || value === '') return '-'
  const number = Number(value)
  if (unit === 'ratio') return number.toFixed(2)
  if (unit === 'count') return number.toFixed(0)
  return Number.isFinite(number) ? number.toFixed(2).replace(/\.00$/, '') : String(value)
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

.eyebrow {
  display: inline-block;
  padding: 6px 12px;
  border-radius: 999px;
  background: linear-gradient(90deg, rgba(220, 38, 38, 0.12), rgba(249, 115, 22, 0.14));
  color: #dc2626;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.08em;
}

.page-title {
  margin: 14px 0 10px;
  font-size: 36px;
  font-weight: 800;
  color: #0f172a;
}

.page-desc {
  margin: 0;
  color: #475569;
  line-height: 1.8;
}

.header-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.status-select {
  width: 140px;
}

.stat-row,
.table-card {
  margin-bottom: 16px;
}

.stat-card,
.table-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}

.stat-card {
  text-align: center;
}

.stat-label {
  color: #64748b;
  font-size: 13px;
  margin-bottom: 8px;
}

.stat-value {
  font-size: 28px;
  font-weight: 900;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chart-title {
  font-size: 16px;
  font-weight: 800;
  color: #0f172a;
}

.muted {
  color: #94a3b8;
  font-size: 12px;
}

.condition-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.condition-item {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #475569;
}

.condition-item .el-input-number {
  width: 120px;
}

@media (max-width: 768px) {
  .page-title {
    font-size: 24px;
  }
  .status-select,
  .header-actions .el-button {
    width: 100%;
  }
}
</style>
