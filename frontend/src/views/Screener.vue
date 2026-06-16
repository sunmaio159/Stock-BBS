<template>
  <div class="screener-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Screener</div>
        <h1 class="page-title">选股器与机会雷达</h1>
        <p class="page-desc">基于因子、趋势、热度和风险条件筛选股票，生成今日机会信号。</p>
      </div>
      <div class="actions">
        <el-select v-model="selectedStrategyId" class="strategy-select" placeholder="选择策略" @change="loadResults">
          <el-option v-for="item in strategies" :key="item.id" :label="item.strategyName" :value="item.id" :disabled="item.enabled !== 1" />
        </el-select>
        <el-button type="primary" :loading="running" :disabled="!canRunSelected" @click="runSelected">运行策略</el-button>
        <el-button :loading="strategiesLoading || resultsLoading || signalsLoading" @click="reload">刷新</el-button>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="9">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">策略模板</span></template>
          <el-empty v-if="!strategies.length" description="暂无策略，请先执行数据库迁移" />
          <div v-else class="strategy-list">
            <div v-for="strategy in strategies" :key="strategy.id" class="strategy-item" :class="{ active: selectedStrategyId === strategy.id }" @click="selectStrategy(strategy.id)">
              <div class="strategy-head">
                <strong>{{ strategy.strategyName }}</strong>
                <el-tag size="small" :type="strategy.enabled === 1 ? 'success' : 'info'">{{ strategy.enabled === 1 ? '启用' : '停用' }}</el-tag>
              </div>
              <div class="muted">{{ strategy.description }}</div>
              <div class="condition-tags">
                <el-tag v-for="condition in strategy.conditions" :key="condition.id" size="small" effect="plain">
                  {{ metricLabel(condition.metricCode) }} {{ condition.operator }} {{ condition.thresholdValue }}
                </el-tag>
              </div>
            </div>
          </div>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="15">
        <el-card class="panel-card" shadow="hover">
          <template #header>
            <div class="card-header">
              <span class="card-title">运行结果</span>
              <span class="muted">{{ results.length }} 条</span>
            </div>
          </template>
          <el-table v-loading="resultsLoading" :data="results" empty-text="暂无结果，请先计算因子并运行策略">
            <el-table-column prop="stockCode" label="代码" width="110" />
            <el-table-column prop="stockName" label="名称" width="140" />
            <el-table-column prop="strategyCode" label="策略" width="130" />
            <el-table-column prop="tradeDate" label="交易日" width="120" />
            <el-table-column label="匹配分" width="100" align="right">
              <template #default="{ row }"><strong>{{ formatNumber(row.matchScore) }}</strong></template>
            </el-table-column>
            <el-table-column prop="matchedConditions" label="命中条件" min-width="280" show-overflow-tooltip />
            <el-table-column prop="runTime" label="运行时间" width="170">
              <template #default="{ row }">{{ formatTime(row.runTime) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="panel-card signals-card" shadow="hover">
      <template #header><span class="card-title">今日机会信号</span></template>
      <el-table v-loading="signalsLoading" :data="signals" empty-text="暂无机会信号">
        <el-table-column prop="stockCode" label="代码" width="110" />
        <el-table-column prop="stockName" label="名称" width="140" />
        <el-table-column prop="signalType" label="类型" width="110" />
        <el-table-column label="级别" width="100">
          <template #default="{ row }"><el-tag :type="row.signalLevel === 'STRONG' ? 'success' : 'info'">{{ row.signalLevel }}</el-tag></template>
        </el-table-column>
        <el-table-column label="分数" width="100" align="right">
          <template #default="{ row }">{{ formatNumber(row.score) }}</template>
        </el-table-column>
        <el-table-column prop="reason" label="原因" min-width="300" show-overflow-tooltip />
        <el-table-column prop="signalTime" label="时间" width="170">
          <template #default="{ row }">{{ formatTime(row.signalTime) }}</template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getScreenerResults, getScreenerStrategies, getTodayOpportunities, runScreener } from '../api/screener'
import { formatNumber, formatTime } from '../utils/format'

const strategies = ref([])
const results = ref([])
const signals = ref([])
const selectedStrategyId = ref(null)
const strategiesLoading = ref(false)
const resultsLoading = ref(false)
const signalsLoading = ref(false)
const running = ref(false)

const selectedStrategy = computed(() => strategies.value.find((item) => item.id === selectedStrategyId.value))
const canRunSelected = computed(() => selectedStrategy.value && selectedStrategy.value.enabled === 1)

onMounted(reload)

async function reload() {
  strategiesLoading.value = true
  try {
    strategies.value = await getScreenerStrategies()
    const enabledStrategies = strategies.value.filter((item) => item.enabled === 1)
    if (!enabledStrategies.some((item) => item.id === selectedStrategyId.value)) {
      selectedStrategyId.value = enabledStrategies[0]?.id || null
    }
    await Promise.all([loadResults(), loadSignals()])
  } catch (error) {
    ElMessage.error('加载选股器数据失败，请稍后重试')
  } finally {
    strategiesLoading.value = false
  }
}

function selectStrategy(id) {
  const strategy = strategies.value.find((item) => item.id === id)
  if (strategy?.enabled !== 1) {
    ElMessage.warning('该策略已停用，不能运行')
    return
  }
  selectedStrategyId.value = id
  loadResults()
}

async function loadResults() {
  resultsLoading.value = true
  try {
    results.value = await getScreenerResults(selectedStrategyId.value, 100)
  } catch (error) {
    ElMessage.error('加载运行结果失败，请稍后重试')
  } finally {
    resultsLoading.value = false
  }
}

async function loadSignals() {
  signalsLoading.value = true
  try {
    signals.value = await getTodayOpportunities(100)
  } catch (error) {
    ElMessage.error('加载机会信号失败，请稍后重试')
  } finally {
    signalsLoading.value = false
  }
}

async function runSelected() {
  if (!canRunSelected.value) {
    ElMessage.warning('请选择一个已启用的策略')
    return
  }
  running.value = true
  try {
    const result = await runScreener(selectedStrategyId.value)
    ElMessage.success(`策略运行完成，命中 ${result.matched || 0} 只股票`)
    await Promise.all([loadResults(), loadSignals()])
  } finally {
    running.value = false
  }
}

function metricLabel(metricCode) {
  const labels = {
    total_score: '综合分',
    trend_score: '趋势分',
    heat_score: '热度分',
    risk_score: '风险分',
    change_pct: '涨跌幅',
    volume_ratio: '量比',
  }
  return labels[metricCode] || metricCode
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
.strategy-select {
  width: 220px;
}
.panel-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}
.card-header,
.strategy-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.card-title {
  font-weight: 800;
  color: #0f172a;
}
.strategy-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.strategy-item {
  padding: 12px;
  border-radius: 14px;
  background: #f8fbff;
  cursor: pointer;
  border: 1px solid transparent;
}
.strategy-item.active {
  border-color: #2563eb;
  background: #eff6ff;
}
.condition-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 10px;
}
.signals-card {
  margin-top: 16px;
}
.muted {
  color: #94a3b8;
  font-size: 12px;
  line-height: 1.6;
}
</style>
