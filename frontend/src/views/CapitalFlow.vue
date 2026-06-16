<template>
  <div class="capital-flow-page">
    <h1 class="page-title">资金流向</h1>
    <p class="page-desc">个股大单/中单/小单资金净流入</p>

    <el-row :gutter="12">
      <el-col :span="8" v-for="item in topFlows" :key="item.code">
        <el-card shadow="hover" class="flow-card">
          <template #header>
            <div class="card-h">
              <span>{{ item.name }}</span>
              <span class="code-tag">{{ item.code }}</span>
            </div>
          </template>
          <div class="flow-row"><label>净流入</label><span :class="item.netInflow > 0 ? 'up' : 'down'">{{ item.netInflow }}万</span></div>
          <div class="flow-row"><label>主力</label><span :class="item.mainForce > 0 ? 'up' : 'down'">{{ item.mainForce }}万</span></div>
          <div class="flow-row"><label>散户</label><span class="down">{{ item.retail }}万</span></div>
        </el-card>
      </el-col>
    </el-row>

    <el-empty v-if="!topFlows.length" description="暂无资金流向数据，请先采集" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../utils/request'

const topFlows = ref([])

onMounted(async () => {
  try {
    const data = await request({ url: '/capital/northbound/rank', method: 'get', params: { limit: 9 } })
    topFlows.value = Array.isArray(data) ? data : []
  } catch (e) {
    // silent
  }
})
</script>

<style scoped>
.page-title { font-size: 22px; font-weight: 700; margin: 0 0 4px; }
.page-desc { color: #999; margin-bottom: 20px; }
.flow-card { margin-bottom: 12px; }
.card-h { display: flex; justify-content: space-between; align-items: center; }
.code-tag { color: #999; font-size: 12px; }
.flow-row { display: flex; justify-content: space-between; padding: 4px 0; font-size: 14px; }
.flow-row label { color: #666; }
.up { color: #f56c6c; font-weight: 600; }
.down { color: #67c23a; font-weight: 600; }
</style>
