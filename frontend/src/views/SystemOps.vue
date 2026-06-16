<template>
  <div class="system-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Operations</div>
        <h1 class="page-title">系统运维与可观测性</h1>
        <p class="page-desc">查看运行健康、JVM 指标、数据规模和最近采集异常，避免平台静默失败。</p>
      </div>
      <el-button type="primary" :loading="loading" @click="reload">刷新</el-button>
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
      <el-col :xs="24" :lg="10">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">健康检查</span></template>
          <el-skeleton v-if="loading && !health" :rows="4" animated />
          <div v-else class="check-list">
            <div v-for="item in healthChecks" :key="item.key" class="check-item">
              <div>
                <strong>{{ item.label }}</strong>
                <div class="muted">{{ item.message || '正常' }}</div>
              </div>
              <el-tag :type="item.status === 'UP' ? 'success' : 'danger'">{{ item.status }}</el-tag>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="14">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">JVM 与数据指标</span></template>
          <el-row :gutter="12" class="metric-grid">
            <el-col :xs="12" :md="8" v-for="item in metricCards" :key="item.label">
              <div class="metric-item">
                <div class="summary-label">{{ item.label }}</div>
                <div class="metric-value">{{ item.value }}</div>
              </div>
            </el-col>
          </el-row>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="panel-card errors-card" shadow="hover">
      <template #header>
        <div class="card-header">
          <span class="card-title">最近采集异常</span>
          <span class="muted">{{ errors.length }} 条</span>
        </div>
      </template>
      <el-table v-loading="loading" :data="errors" empty-text="暂无失败或空结果任务">
        <el-table-column prop="taskName" label="任务" min-width="160" show-overflow-tooltip />
        <el-table-column prop="taskType" label="类型" width="130" />
        <el-table-column prop="targetCode" label="对象" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="row.status === 'FAILED' ? 'danger' : 'warning'">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="errorMessage" label="错误信息" min-width="300" show-overflow-tooltip />
        <el-table-column prop="startTime" label="开始时间" width="170">
          <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getSystemErrors, getSystemHealth, getSystemMetrics } from '../api/system'
import { formatTime } from '../utils/format'

const loading = ref(false)
const health = ref(null)
const metrics = ref(null)
const errors = ref([])

onMounted(reload)

const summaryCards = computed(() => [
  { label: '系统状态', value: health.value?.status || '-', color: health.value?.status === 'UP' ? '#16a34a' : '#d97706', hint: '数据库/Redis/运行时' },
  { label: '运行时长', value: formatDuration(metrics.value?.uptimeSeconds || health.value?.uptimeSeconds), color: '#2563eb', hint: '当前进程 uptime' },
  { label: '堆内存', value: formatPercent(metrics.value?.memory?.heapUsedBytes, metrics.value?.memory?.heapMaxBytes), color: '#7c3aed', hint: formatBytes(metrics.value?.memory?.heapUsedBytes) },
  { label: '异常任务', value: errors.value.length, color: errors.value.length ? '#dc2626' : '#16a34a', hint: '最近失败/空结果' },
])

const healthChecks = computed(() => {
  const checks = health.value?.checks || {}
  return [
    checkItem('database', 'MySQL 数据库', checks.database),
    checkItem('redis', 'Redis 缓存', checks.redis),
    checkItem('runtime', 'Java 运行时', checks.runtime),
  ]
})

const metricCards = computed(() => {
  const data = metrics.value?.data || {}
  return [
    { label: '线程数', value: metrics.value?.threads?.current ?? '-' },
    { label: 'CPU 核心', value: metrics.value?.availableProcessors ?? '-' },
    { label: '股票数', value: data.stocks ?? 0 },
    { label: '行情快照', value: data.quotes ?? 0 },
    { label: '日 K', value: data.klines ?? 0 },
    { label: '因子记录', value: data.factors ?? 0 },
    { label: '告警事件', value: data.alerts ?? 0 },
    { label: '机会信号', value: data.opportunities ?? 0 },
    { label: 'JVM 最大内存', value: formatBytes(metrics.value?.memory?.jvmMaxBytes) },
  ]
})

async function reload() {
  loading.value = true
  try {
    const [healthResult, metricsResult, errorsResult] = await Promise.all([
      getSystemHealth(),
      getSystemMetrics(),
      getSystemErrors(20),
    ])
    health.value = healthResult
    metrics.value = metricsResult
    errors.value = errorsResult
  } catch (error) {
    ElMessage.error('加载系统运维数据失败，请稍后重试')
  } finally {
    loading.value = false
  }
}

function checkItem(key, label, value = {}) {
  return {
    key,
    label,
    status: value.status || 'UNKNOWN',
    message: value.message || value.response || '',
  }
}

function formatBytes(value) {
  const number = Number(value || 0)
  if (!number) return '-'
  if (number >= 1024 * 1024 * 1024) return `${(number / 1024 / 1024 / 1024).toFixed(1)} GB`
  return `${(number / 1024 / 1024).toFixed(1)} MB`
}

function formatPercent(used, total) {
  const usedNumber = Number(used || 0)
  const totalNumber = Number(total || 0)
  if (!usedNumber || !totalNumber || totalNumber < 0) return '-'
  return `${((usedNumber / totalNumber) * 100).toFixed(1)}%`
}

function formatDuration(seconds) {
  const value = Number(seconds || 0)
  if (!value) return '-'
  if (value < 60) return `${value}s`
  if (value < 3600) return `${Math.floor(value / 60)}m ${value % 60}s`
  return `${Math.floor(value / 3600)}h ${Math.floor((value % 3600) / 60)}m`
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
.summary-row {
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
  font-size: 26px;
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
.card-header,
.check-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.check-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.check-item,
.metric-item {
  padding: 14px;
  border-radius: 14px;
  background: #f8fbff;
}
.metric-grid {
  row-gap: 12px;
}
.metric-value {
  font-size: 22px;
  font-weight: 900;
  color: #0f172a;
}
.errors-card {
  margin-top: 16px;
}
</style>
