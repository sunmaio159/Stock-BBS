<template>
  <div class="settings-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Settings</div>
        <h1 class="page-title">系统设置</h1>
        <p class="page-desc">管理监控股票、采集频率与系统配置。</p>
      </div>
    </div>

    <el-card class="settings-card" shadow="hover">
      <template #header>
        <div class="card-header">
          <span class="card-title">监控股票配置</span>
          <el-button type="primary" size="small" @click="showAddDialog = true">+ 新增股票</el-button>
        </div>
      </template>

      <el-table v-loading="loading" :data="configs" style="width: 100%" empty-text="暂无配置">
        <el-table-column prop="stockCode" label="股票代码" width="120" />
        <el-table-column prop="stockName" label="股票名称" width="140" />
        <el-table-column prop="gubaName" label="股吧名称" min-width="140" />
        <el-table-column prop="collectInterval" label="采集间隔(分钟)" width="140" />
        <el-table-column label="监控开关" width="100">
          <template #default="{ row }">
            <el-switch
              v-model="row.isMonitor"
              :active-value="1"
              :inactive-value="0"
              @change="value => toggleMonitor(row, value)"
            />
          </template>
        </el-table-column>
        <el-table-column prop="lastCollectTime" label="上次采集" min-width="160" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button size="small" type="danger" plain @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增对话框 -->
    <el-dialog v-model="showAddDialog" title="新增监控股票" width="500px">
      <el-form :model="addForm" label-width="100px">
        <el-form-item label="股票代码" required>
          <el-input v-model="addForm.stockCode" placeholder="600519" />
        </el-form-item>
        <el-form-item label="股票名称" required>
          <el-input v-model="addForm.stockName" placeholder="贵州茅台" />
        </el-form-item>
        <el-form-item label="股吧名称">
          <el-input v-model="addForm.gubaName" placeholder="贵州茅台吧" />
        </el-form-item>
        <el-form-item label="采集间隔(分)">
          <el-input-number v-model="addForm.collectInterval" :min="5" :max="1440" :step="5" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleAdd">确认新增</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAllStockConfigs, addStockConfigs, deleteStockConfig, updateStockConfig } from '../api/board'

const configs = ref([])
const loading = ref(false)
const saving = ref(false)
const showAddDialog = ref(false)
const addForm = reactive({
  stockCode: '',
  stockName: '',
  gubaName: '',
  collectInterval: 60
})

async function loadConfigs() {
  loading.value = true
  try {
    configs.value = await getAllStockConfigs()
  } catch {
    configs.value = []
  } finally {
    loading.value = false
  }
}

async function toggleMonitor(row, value) {
  const previous = value === 1 ? 0 : 1
  try {
    await updateStockConfig({
      stockCode: row.stockCode,
      isMonitor: value
    })
    ElMessage.success(value === 1 ? '监控已开启' : '监控已关闭')
  } catch {
    row.isMonitor = previous
    ElMessage.error('更新失败')
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确认删除股票 ${row.stockCode} ${row.stockName}？`, '确认')
    await deleteStockConfig(row.stockCode)
    ElMessage.success('已删除')
    await loadConfigs()
  } catch {
    // cancelled or error
  }
}

async function handleAdd() {
  if (!addForm.stockCode || !addForm.stockName) {
    ElMessage.warning('股票代码和名称为必填')
    return
  }
  saving.value = true
  try {
    await addStockConfigs([{
      stockCode: addForm.stockCode,
      stockName: addForm.stockName,
      gubaName: addForm.gubaName || addForm.stockName + '吧',
      collectInterval: addForm.collectInterval
    }])
    ElMessage.success('新增成功')
    showAddDialog.value = false
    addForm.stockCode = ''
    addForm.stockName = ''
    addForm.gubaName = ''
    addForm.collectInterval = 60
    await loadConfigs()
  } catch {
    ElMessage.error('新增失败')
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  loadConfigs()
})
</script>

<style scoped>
.page-header {
  margin-bottom: 18px;
}

.eyebrow {
  display: inline-block;
  padding: 6px 12px;
  border-radius: 999px;
  background: linear-gradient(90deg, rgba(37, 99, 235, 0.14), rgba(56, 189, 248, 0.16));
  color: #1d4ed8;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.08em;
}

.page-title {
  margin: 14px 0 10px;
  font-size: 36px;
  font-weight: 800;
  line-height: 1.1;
  color: #0f172a;
}

.page-desc {
  margin: 0;
  color: #475569;
  line-height: 1.8;
  font-size: 15px;
}

.settings-card {
  border: none;
  border-radius: 20px;
  box-shadow: 0 18px 36px rgba(15, 23, 42, 0.08);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-title {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

@media (max-width: 768px) {
  .page-title { font-size: 24px; }
}
</style>
