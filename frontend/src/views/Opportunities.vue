<template>
  <div class="opportunities-page">
    <h1 class="page-title">机会发现</h1>
    <p class="page-desc">当日盘面机会信号汇总</p>

    <el-table :data="signals" v-loading="loading" style="width:100%" stripe size="small">
      <el-table-column prop="stockCode" label="代码" width="100" />
      <el-table-column prop="stockName" label="名称" width="120" />
      <el-table-column prop="signalType" label="信号类型" width="120">
        <template #default="{ row }">
          <el-tag :type="row.signalType === 'BUY' ? 'success' : 'warning'" size="small">{{ row.signalType || 'SIGNAL' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="signalScore" label="评分" width="80" sortable />
      <el-table-column prop="reason" label="理由" min-width="200" show-overflow-tooltip />
      <el-table-column prop="createTime" label="时间" width="160" />
    </el-table>
    <el-empty v-if="!loading && !signals.length" description="暂无机会信号" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../utils/request'

const loading = ref(false)
const signals = ref([])

onMounted(async () => {
  loading.value = true
  try {
    const data = await request({ url: '/opportunities/today', method: 'get', params: { limit: 100 } })
    signals.value = Array.isArray(data) ? data : []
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
