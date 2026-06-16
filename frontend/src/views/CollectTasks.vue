<template>
  <div class="collect-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Collect</div>
        <h1 class="page-title">采集任务中心</h1>
        <p class="page-desc">跟踪采集任务最近运行状态、耗时、成功数量和失败原因。</p>
      </div>
      <el-button :loading="loading" @click="reload">刷新</el-button>
    </div>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="16">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">任务列表</span></template>
          <el-table v-loading="loading" :data="tasks" empty-text="暂无任务">
            <el-table-column prop="taskName" label="任务" min-width="180" />
            <el-table-column prop="sourceType" label="数据源" width="110" />
            <el-table-column prop="taskType" label="类型" width="150" />
            <el-table-column label="最近状态" width="110">
              <template #default="{ row }"><el-tag :type="statusType(row.lastStatus)">{{ row.lastStatus || '未运行' }}</el-tag></template>
            </el-table-column>
            <el-table-column label="耗时" width="100">
              <template #default="{ row }">{{ row.lastDurationMs ? `${row.lastDurationMs}ms` : '-' }}</template>
            </el-table-column>
            <el-table-column prop="lastErrorMessage" label="失败原因" min-width="180" show-overflow-tooltip />
            <el-table-column label="操作" width="280" fixed="right">
              <template #default="{ row }">
                <div class="task-actions">
                  <el-input
                    v-if="row.taskType === 'MARKET_KLINE_DAY' || row.taskType === 'MARKET_QUOTE' || row.taskType === 'FACTOR_DAILY'"
                    v-model="targetCodes[row.id]"
                    size="small"
                    placeholder="股票代码，逗号分隔"
                    class="target-input"
                    @click.stop
                  />
                  <el-button size="small" type="primary" link :loading="runningId === row.id" @click="runTask(row)">运行</el-button>
                  <el-popconfirm title="确定删除该任务？将同时清除所有运行记录。" @confirm="handleDelete(row)">
                    <template #reference>
                      <el-button size="small" type="danger" link>删除</el-button>
                    </template>
                  </el-popconfirm>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>

      <el-col :xs="24" :lg="8">
        <el-card class="panel-card" shadow="hover">
          <template #header><span class="card-title">数据源健康</span></template>
          <el-empty v-if="!sources.length" description="暂无数据源状态" />
          <div v-else class="source-item" v-for="source in sources" :key="source.sourceType">
            <div class="source-head">
              <strong>{{ source.sourceType }}</strong>
              <el-tag :type="source.status === 'UP' ? 'success' : source.status === 'DOWN' ? 'danger' : 'info'">{{ source.status }}</el-tag>
            </div>
            <div class="source-meta">最近成功：{{ formatTime(source.lastSuccessTime) }}</div>
            <div class="source-meta error" v-if="source.lastErrorMessage">{{ source.lastErrorMessage }}</div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card class="panel-card runs-card" shadow="hover">
      <template #header><span class="card-title">最近运行记录</span></template>
      <el-table :data="runs" empty-text="点击任务行或运行任务后查看记录" size="small">
        <el-table-column prop="startTime" label="开始时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column prop="targetCode" label="目标" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="statusType(row.status)">{{ row.status }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="successCount" label="成功数" width="90" />
        <el-table-column prop="durationMs" label="耗时(ms)" width="110" />
        <el-table-column prop="errorMessage" label="错误" min-width="240" show-overflow-tooltip />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { deleteCollectTask, getCollectTaskRuns, getCollectTasks, getDataSources, runCollectTask } from '../api/collect'
import { formatTime } from '../utils/format'
import { DEFAULT_STOCK_CODE, DEFAULT_STOCK_CODES } from '../constants'

const tasks = ref([])
const sources = ref([])
const runs = ref([])
const loading = ref(false)
const runningId = ref(null)
const targetCodes = ref({})

onMounted(reload)

async function reload() {
  loading.value = true
  try {
    const [taskResult, sourceResult] = await Promise.all([getCollectTasks(), getDataSources()])
    tasks.value = taskResult
    sources.value = sourceResult
    if (tasks.value[0]) await loadRuns(tasks.value[0].id)
  } finally {
    loading.value = false
  }
}

async function runTask(task) {
  runningId.value = task.id
  try {
    const input = (targetCodes.value[task.id] || '').trim()
    let payload
    if (task.taskType === 'MARKET_KLINE_DAY') {
      payload = { stockCode: input || DEFAULT_STOCK_CODE }
    } else if (task.taskType === 'MARKET_QUOTE' || task.taskType === 'FACTOR_DAILY') {
      const codes = input ? input.split(/[,，\s]+/).filter(Boolean) : DEFAULT_STOCK_CODES
      payload = { codes }
    } else {
      payload = {}
    }
    const result = await runCollectTask(task.id, payload)
    ElMessage.success(`任务完成：${result.status || 'SUCCESS'}，保存 ${result.saved || 0} 条`)
    await Promise.all([reload(), loadRuns(task.id)])
  } finally {
    runningId.value = null
  }
}

async function loadRuns(id) {
  runs.value = await getCollectTaskRuns(id, 50).catch(() => [])
}

async function handleDelete(row) {
  await deleteCollectTask(row.id)
  ElMessage.success(`已删除任务：${row.taskName}`)
  await reload()
}

function statusType(status) {
  if (status === 'SUCCESS' || status === 'UP') return 'success'
  if (status === 'FAILED' || status === 'DOWN') return 'danger'
  if (status === 'EMPTY') return 'warning'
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
.panel-card {
  border: none;
  border-radius: 18px;
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}
.card-title {
  font-weight: 800;
  color: #0f172a;
}
.runs-card {
  margin-top: 16px;
}
.source-item {
  padding: 12px;
  border-radius: 14px;
  background: #f8fbff;
  margin-bottom: 12px;
}
.source-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.source-meta {
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}
.source-meta.error {
  color: #dc2626;
}
.task-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}
.target-input {
  width: 140px;
}
</style>
