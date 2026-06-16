<template>
  <div class="quality-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Quality</div>
        <h1 class="page-title">数据质量</h1>
        <p class="page-desc">检查行情、日 K、因子和采集任务异常，定位缺失数据与失败原因。</p>
      </div>
      <div class="actions">
        <el-select v-model="status" class="status-select" @change="loadResults">
          <el-option label="全部" value="" />
          <el-option label="通过" value="PASS" />
          <el-option label="警告" value="WARN" />
          <el-option label="失败" value="FAIL" />
        </el-select>
        <el-button type="primary" :loading="checking" @click="runCheck">运行检查</el-button>
        <el-button :loading="loading" @click="reload">刷新</el-button>
      </div>
    </div>

    <el-row :gutter="16" class="summary-row">
      <el-col :xs="12" :md="6" v-for="item in summaryCards" :key="item.label">
        <el-card class="summary-card" shadow="hover">
          <div class="summary-label">{{ item.label }}</div>
          <div class="summary-value" :style="{ color: item.color }">{{ item.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="panel-card" shadow="hover">
      <el-table v-loading="loading" :data="results" empty-text="暂无质量检查结果，请先运行检查" style="width: 100%">
        <el-table-column prop="checkTime" label="检查时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.checkTime) }}</template>
        </el-table-column>
        <el-table-column prop="ruleName" label="规则" min-width="150" show-overflow-tooltip />
        <el-table-column prop="ruleType" label="类型" width="100" />
        <el-table-column prop="targetCode" label="对象" width="130" show-overflow-tooltip />
        <el-table-column label="状态" width="90">
          <template #default="{ row }"><el-tag :type="statusType(row.status)">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column label="级别" width="100">
          <template #default="{ row }"><el-tag :type="severityType(row.severity)" effect="plain">{{ row.severity }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="message" label="说明" min-width="260" show-overflow-tooltip />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getDataQualityResults, getDataQualitySummary, runDataQualityCheck } from '../api/quality'
import { formatTime } from '../utils/format'

const status = ref('')
const results = ref([])
const summary = ref([])
const loading = ref(false)
const checking = ref(false)

const summaryCards = computed(() => {
  const map = Object.fromEntries((summary.value || []).map(item => [item.status, Number(item.count || 0)]))
  return [
    { label: '通过', value: map.PASS || 0, color: '#16a34a' },
    { label: '警告', value: map.WARN || 0, color: '#d97706' },
    { label: '失败', value: map.FAIL || 0, color: '#dc2626' },
    { label: '总数', value: Object.values(map).reduce((sum, value) => sum + value, 0), color: '#2563eb' },
  ]
})

onMounted(reload)

async function reload() {
  await Promise.all([loadResults(), loadSummary()])
}

async function loadResults() {
  loading.value = true
  try {
    results.value = await getDataQualityResults(status.value, 200)
  } finally {
    loading.value = false
  }
}

async function loadSummary() {
  summary.value = await getDataQualitySummary().catch(() => [])
}

async function runCheck() {
  checking.value = true
  try {
    const result = await runDataQualityCheck()
    ElMessage.success(`检查完成：通过 ${result.pass || 0}，警告 ${result.warn || 0}，失败 ${result.fail || 0}`)
    await reload()
  } finally {
    checking.value = false
  }
}

function statusType(value) {
  if (value === 'PASS') return 'success'
  if (value === 'FAIL') return 'danger'
  if (value === 'WARN') return 'warning'
  return 'info'
}

function severityType(value) {
  if (value === 'CRITICAL') return 'danger'
  if (value === 'WARN') return 'warning'
  return 'info'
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
.status-select {
  width: 120px;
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
  font-size: 28px;
  font-weight: 900;
}
</style>
