<template>
  <div class="datasource-page">
    <h1 class="page-title">数据源健康</h1>
    <p class="page-desc">行情数据源状态监控</p>

    <el-row :gutter="12">
      <el-col :span="8" v-for="src in sources" :key="src.name">
        <el-card shadow="hover" class="src-card">
          <template #header>
            <div class="card-h">
              <span>{{ src.name }}</span>
              <el-tag :type="src.status === 'OK' ? 'success' : (src.status === 'WARN' ? 'warning' : 'danger')" size="small">
                {{ src.status }}
              </el-tag>
            </div>
          </template>
          <div class="row"><label>最后成功</label><span>{{ src.lastSuccess || '-' }}</span></div>
          <div class="row"><label>最后失败</label><span>{{ src.lastError || '-' }}</span></div>
          <div class="row"><label>错误信息</label><span class="err-msg">{{ src.errorMsg || '-' }}</span></div>
          <div class="row"><label>成功率 (24h)</label><span>{{ src.successRate ?? '-' }}%</span></div>
        </el-card>
      </el-col>
    </el-row>

    <el-empty v-if="!sources.length" description="暂无数据源状态" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../utils/request'

const sources = ref([])

onMounted(async () => {
  try {
    const data = await request({ url: '/collect/sources', method: 'get' })
    sources.value = Array.isArray(data) ? data.map(s => ({
      name: s.sourceName || s.sourceType || '未知',
      status: s.status || 'UNKNOWN',
      lastSuccess: s.lastSuccessTime || '',
      lastError: s.lastErrorTime || '',
      errorMsg: s.errorMessage || '',
      successRate: s.successRate
    })) : []
  } catch (e) {
    // silent
  }
})
</script>

<style scoped>
.page-title { font-size: 22px; font-weight: 700; margin: 0 0 4px; }
.page-desc { color: #999; margin-bottom: 20px; }
.src-card { margin-bottom: 12px; }
.card-h { display: flex; justify-content: space-between; align-items: center; }
.row { display: flex; justify-content: space-between; padding: 4px 0; font-size: 13px; }
.row label { color: #666; }
.err-msg { max-width: 160px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #f56c6c; }
</style>
