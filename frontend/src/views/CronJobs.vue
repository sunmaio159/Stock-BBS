<template>
  <div class="cron-jobs-page">
    <h1 class="page-title">定时任务</h1>
    <p class="page-desc">采集和推送任务运行情况</p>

    <el-table :data="tasks" v-loading="loading" style="width:100%" stripe size="small">
      <el-table-column prop="taskType" label="任务类型" width="180" />
      <el-table-column prop="taskName" label="任务名称" min-width="150" />
      <el-table-column label="最后执行" width="160">
        <template #default="{ row }">{{ row.lastRunTime || '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.lastStatus === 'SUCCESS' ? 'success' : 'danger'" size="small">
            {{ row.lastStatus || '未执行' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="最近次数" width="80">
        <template #default="{ row }">{{ row.runCount ?? '-' }}</template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && !tasks.length" description="暂无定时任务" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../utils/request'

const loading = ref(false)
const tasks = ref([])

onMounted(async () => {
  loading.value = true
  try {
    const data = await request({ url: '/collect/tasks', method: 'get' })
    tasks.value = Array.isArray(data) ? data : []
  } catch (e) {
    // silent
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.page-title { font-size: 22px; font-weight: 700; margin: 0 0 4px; }
.page-desc { color: #999; margin-bottom: 20px; }
</style>
