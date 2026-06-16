<template>
  <div class="board-page">
    <div class="page-header">
      <div>
        <div class="eyebrow">Board</div>
        <h1 class="page-title">采集看板</h1>
        <p class="page-desc">支持按股票代码查询帖子、手动触发采集，并分页浏览最新结果。</p>
      </div>
    </div>

    <el-card class="query-card" shadow="hover">
      <el-form :inline="!isMobile" :model="query" class="query-form" @submit.prevent>
        <el-form-item label="监控股票">
          <el-select
            v-model="query.code"
            class="stock-select"
            placeholder="输入代码或名称搜索"
            filterable
            clearable
            @change="handleStockChange"
          >
            <el-option
              v-for="stock in stockOptions"
              :key="stock.code"
              :label="stock.label"
              :value="stock.code"
            >
              <div class="stock-option">
                <span>{{ stock.name }}</span>
                <small>{{ stock.code }}</small>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="关键词">
          <el-input v-model.trim="query.keyword" placeholder="飙升" clearable @keyup.enter="handleSearch" />
        </el-form-item>
        <el-form-item class="query-action">
          <el-button type="primary" :loading="loading" @click="handleSearch">查询结果</el-button>
        </el-form-item>
        <el-form-item class="query-action">
          <el-button plain :loading="crawling" :disabled="!query.code" @click="handleCrawl">手动采集</el-button>
        </el-form-item>
      </el-form>

      <div v-if="crawlSummary" class="crawl-summary">
        <div class="summary-header">
          <div class="summary-title">最近一次采集结果</div>
          <div class="summary-time">{{ formatTime(crawlSummary.timestamp) }}</div>
        </div>
        <div class="summary-grid">
          <div class="summary-item">
            <span class="summary-label">请求股票</span>
            <strong class="summary-value summary-stock">{{ formatStockLabel(crawlSummary.codes?.[0] || query.code) }}</strong>
          </div>
          <div class="summary-item">
            <span class="summary-label">列表抓取</span>
            <strong class="summary-value">{{ crawlSummary.fetched ?? 0 }}</strong>
          </div>
          <div class="summary-item">
            <span class="summary-label">新增入库</span>
            <strong class="summary-value success">{{ crawlSummary.added ?? 0 }}</strong>
          </div>
          <div class="summary-item">
            <span class="summary-label">补全更新</span>
            <strong class="summary-value warning">{{ crawlSummary.updated ?? 0 }}</strong>
          </div>
          <div class="summary-item">
            <span class="summary-label">跳过未变更</span>
            <strong class="summary-value">{{ crawlSummary.unchanged ?? 0 }}</strong>
          </div>
          <div class="summary-item">
            <span class="summary-label">实际保存</span>
            <strong class="summary-value">{{ crawlSummary.saved ?? 0 }}</strong>
          </div>
        </div>
        <div v-if="dimensionSummary" class="dimension-summary">
          <div class="dimension-card">
            <span class="dimension-label">最新发帖（前 {{ dimensionSummary.latestPost?.pages || 2 }} 页）</span>
            <strong>{{ dimensionSummary.latestPost?.fetched ?? 0 }}</strong>
          </div>
          <div class="dimension-card">
            <span class="dimension-label">最新评论（前 {{ dimensionSummary.latestReply?.pages || 2 }} 页）</span>
            <strong>{{ dimensionSummary.latestReply?.fetched ?? 0 }}</strong>
          </div>
          <div class="dimension-card">
            <span class="dimension-label">去重后列表</span>
            <strong>{{ dimensionSummary.uniqueFetched ?? crawlSummary.fetched ?? 0 }}</strong>
          </div>
        </div>
        <el-alert v-if="crawlSummary.error" type="error" :closable="false" :title="crawlSummary.error" show-icon />
      </div>

      <div class="table-meta">
        <span>当前股票：<strong>{{ currentStockLabel }}</strong></span>
        <span>共匹配 <strong>{{ total }}</strong> 条内容</span>
      </div>

      <el-tabs v-model="activeContentTab" class="content-tabs" @tab-change="handleContentTabChange">
        <el-tab-pane label="最新发帖" name="posts">
          <el-table v-loading="loading" :data="tableData" style="width: 100%" class="board-table" empty-text="暂无匹配帖子">
            <el-table-column label="标题" min-width="300" show-overflow-tooltip>
              <template #default="{ row }">
                <el-button class="title-link" link type="primary" @click="openComments(row)">
                  {{ row.title || '无标题' }}
                </el-button>
              </template>
            </el-table-column>
            <el-table-column prop="author" label="作者" min-width="120" width="160" />
            <el-table-column label="评论数" width="100" align="center">
              <template #default="{ row }">
                {{ row.commentCount ?? row.postCommentCount ?? 0 }}
              </template>
            </el-table-column>
            <el-table-column prop="publishTime" label="发帖时间" min-width="180" width="220" />
          </el-table>
        </el-tab-pane>
        <el-tab-pane label="最新评论" name="comments">
          <el-table v-loading="loading" :data="tableData" style="width: 100%" class="board-table" empty-text="暂无匹配帖子">
            <el-table-column label="标题" min-width="300" show-overflow-tooltip>
              <template #default="{ row }">
                <el-button class="title-link" link type="primary" @click="openComments(row)">
                  {{ row.title || '无标题' }}
                </el-button>
              </template>
            </el-table-column>
            <el-table-column prop="author" label="作者" min-width="120" width="160" />
            <el-table-column label="评论数" width="100" align="center">
              <template #default="{ row }">
                {{ row.commentCount ?? row.postCommentCount ?? 0 }}
              </template>
            </el-table-column>
            <el-table-column prop="publishTime" label="发帖时间" min-width="180" width="220" />
          </el-table>
        </el-tab-pane>
      </el-tabs>

      <div class="pagination-wrap">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :current-page="currentPage"
          :page-size="query.size"
          :total="total"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <el-dialog v-model="commentsDialogVisible" width="760px" class="comments-dialog" destroy-on-close>
      <template #header>
        <div class="dialog-title">
          <div class="dialog-stock">{{ selectedPost ? formatStockLabel(selectedPost.stockCode) : '' }}</div>
          <div class="dialog-post-title">{{ selectedPost?.title || '帖子评论' }}</div>
        </div>
      </template>

      <div class="comments-toolbar">
        <span>帖子 ID：{{ selectedPost?.fid || '-' }}</span>
        <el-button size="small" plain :loading="commentCrawling" @click="crawlSelectedComments">
          {{ commentCrawling ? '采集中…' : '采集/刷新评论' }}
        </el-button>
      </div>

      <el-alert
        v-if="commentSummary?.error"
        type="warning"
        :title="commentSummary.error"
        :closable="false"
        show-icon
        class="comment-alert"
      />
      <el-alert
        v-else-if="commentSummary"
        type="success"
        :title="`本次评论抓取 ${commentSummary.fetched ?? 0} 条，新增 ${commentSummary.added ?? 0} 条`"
        :closable="false"
        show-icon
        class="comment-alert"
      />

      <el-table v-loading="commentLoading" :data="comments" empty-text="暂无评论，可点击采集/刷新评论" max-height="460">
        <el-table-column prop="replyFloor" label="#" width="70" />
        <el-table-column label="评论" min-width="360">
          <template #default="{ row }">
            <div class="comment-content">{{ row.content || '无内容' }}</div>
            <div class="comment-meta">
              <span>{{ row.author || '匿名用户' }}</span>
              <span v-if="row.replyTime">{{ row.replyTime }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="likeCount" label="点赞" width="80" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { crawlPostComments, crawlPosts, getMonitoredCodes, getPostComments, getPostList } from '../api/board'
import { formatTime } from '../utils/format'
import { DEFAULT_STOCK_CODES } from '../constants'
import { useAppStore } from '../stores/app'

const appStore = useAppStore()
const isMobile = computed(() => appStore.isMobile)
const fallbackCodes = DEFAULT_STOCK_CODES
const query = reactive({ code: '', keyword: '', page: 0, commentPage: 0, size: 10 })
const tableData = ref([])
const total = ref(0)
const loading = ref(false)
const crawling = ref(false)
const crawlSummary = ref(null)
const monitoredCodes = ref([])
const stockNames = reactive({})
const activeContentTab = ref('posts')
const commentsDialogVisible = ref(false)
const selectedPost = ref(null)
const comments = ref([])
const commentLoading = ref(false)
const commentCrawling = ref(false)
const commentSummary = ref(null)
// viewportWidth 和 isMobile 已由 useAppStore 提供
const currentStockLabel = computed(() => formatStockLabel(query.code))
const currentPage = computed(() => (activeContentTab.value === 'posts' ? query.page : query.commentPage) + 1)
const stockOptions = computed(() => monitoredCodes.value.map(code => ({
  code,
  name: stockNames[code] || code,
  label: formatStockLabel(code),
})))
const dimensionSummary = computed(() => {
  const dimensions = crawlSummary.value?.dimensions || {}
  return dimensions[query.code] || dimensions[crawlSummary.value?.codes?.[0]] || null
})

onMounted(async () => {
  window.addEventListener('resize', appStore.updateViewport)
  await initMonitoredCodes()
  await load()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', appStore.updateViewport)
})

async function initMonitoredCodes() {
  try {
    const codeMap = await getMonitoredCodes()
    Object.assign(stockNames, codeMap || {})
    monitoredCodes.value = Object.keys(codeMap || {})
  } catch {
    monitoredCodes.value = []
  }

  query.code = monitoredCodes.value[0] || fallbackCodes[0]
}

async function load() {
  await loadPosts()
}

async function loadPosts() {
  loading.value = true
  try {
    const items = await getPostList({
      code: query.code,
      keyword: query.keyword,
      source: activeContentTab.value === 'comments' ? 'LATEST_REPLY' : 'LATEST_POST',
      page: activeContentTab.value === 'comments' ? query.commentPage : query.page,
      size: query.size,
    })
    tableData.value = items.content ?? []
    total.value = items.totalElements ?? tableData.value.length
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.page = 0
  query.commentPage = 0
  load()
}

function handleStockChange() {
  query.page = 0
  query.commentPage = 0
  load()
}

function handleContentTabChange() {
  tableData.value = []
  total.value = 0
  load()
}

async function handleCrawl() {
  if (!query.code) {
    ElMessage.warning('请先输入股票代码')
    return
  }

  try {
    await ElMessageBox.confirm(
      `确认采集股票 ${formatStockLabel(query.code)} 的帖子？`,
      '确认采集',
      { confirmButtonText: '确认采集', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }

  crawling.value = true
  try {
    const code = query.code.trim()
    const result = await crawlPosts({ codes: [code] })
    crawlSummary.value = result
    if (result.error) {
      ElMessage.error(result.error)
    } else if ((result.fetched ?? 0) === 0) {
      ElMessage.warning('采集完成，但接口和页面兜底都未解析到帖子，请确认股票代码或稍后重试')
    } else if ((result.saved ?? 0) === 0 && (result.unchanged ?? 0) > 0) {
      ElMessage.info(`采集完成，抓到 ${result.fetched ?? 0} 条，已是最新数据`)
    } else {
      ElMessage.success(`采集完成，保存 ${result.saved ?? 0} 条，新增 ${result.added ?? 0} 条`)
    }
    query.page = 0
    await load()
  } catch (error) {
    ElMessage.error(error?.response?.data?.error || error?.response?.data?.message || '采集失败，请查看后端日志')
  } finally {
    crawling.value = false
  }
}

async function openComments(post) {
  selectedPost.value = post
  comments.value = []
  commentSummary.value = null
  commentsDialogVisible.value = true
  await loadComments(post)
}

async function loadComments(post = selectedPost.value) {
  if (!post?.fid) return
  commentLoading.value = true
  try {
    comments.value = await getPostComments(post.fid)
  } catch (error) {
    comments.value = []
    ElMessage.error(error?.response?.data?.error || error?.response?.data?.message || '加载评论失败')
  } finally {
    commentLoading.value = false
  }
}

async function crawlSelectedComments() {
  if (!selectedPost.value?.fid) return
  commentCrawling.value = true
  commentSummary.value = null
  try {
    const result = await crawlPostComments(selectedPost.value.fid, selectedPost.value.stockCode)
    commentSummary.value = result
    if (result.error) {
      ElMessage.warning(result.error)
    } else {
      ElMessage.success(`评论采集完成，抓取 ${result.fetched ?? 0} 条，新增 ${result.added ?? 0} 条`)
    }
    await loadComments(selectedPost.value)
  } catch (error) {
    ElMessage.error(error?.response?.data?.error || error?.response?.data?.message || '评论采集失败')
  } finally {
    commentCrawling.value = false
  }
}

function handlePageChange(page) {
  if (activeContentTab.value === 'comments') {
    query.commentPage = page - 1
  } else {
    query.page = page - 1
  }
  load()
}

function formatStockLabel(code) {
  if (!code) return '未填写'
  const name = stockNames[code]
  return name && name !== code ? `${name}（${code}）` : code
}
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

.query-card {
  border: none;
  border-radius: 20px;
  background: linear-gradient(180deg, #ffffff 0%, #f8fbff 100%);
  box-shadow: 0 18px 36px rgba(15, 23, 42, 0.08);
}

.query-form {
  margin-bottom: 10px;
}

.stock-select {
  width: 220px;
}

.stock-option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.stock-option small {
  color: #94a3b8;
}

.content-tabs {
  margin-top: 4px;
}

.crawl-summary {
  margin-bottom: 16px;
  padding: 18px;
  border-radius: 18px;
  background: linear-gradient(135deg, #ecf5ff, #f8fbff);
  border: 1px solid rgba(37, 99, 235, 0.08);
}

.summary-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.summary-title {
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
}

.summary-time {
  color: #7b8494;
  font-size: 12px;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.summary-item {
  padding: 14px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(37, 99, 235, 0.08);
}

.summary-label {
  display: block;
  margin-bottom: 8px;
  color: #7b8494;
  font-size: 12px;
}

.summary-value {
  color: #0f172a;
  font-size: 24px;
  font-weight: 800;
  line-height: 1.3;
  word-break: break-word;
}

.summary-value.success {
  color: #16a34a;
}

.summary-value.warning {
  color: #d97706;
}

.summary-stock {
  font-size: 20px;
}

.dimension-summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.dimension-card {
  padding: 12px 14px;
  border-radius: 14px;
  background: #ffffff;
  border: 1px solid rgba(37, 99, 235, 0.1);
}

.dimension-label {
  display: block;
  margin-bottom: 6px;
  color: #64748b;
  font-size: 12px;
}

.dimension-card strong {
  color: #2563eb;
  font-size: 22px;
  font-weight: 900;
}

.title-link {
  height: auto;
  min-height: 24px;
  padding: 0;
  text-align: left;
  white-space: normal;
  line-height: 1.5;
}

.dialog-title {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.dialog-stock {
  color: #2563eb;
  font-size: 13px;
  font-weight: 700;
}

.dialog-post-title {
  color: #0f172a;
  font-size: 16px;
  font-weight: 800;
  line-height: 1.5;
}

.comments-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
  color: #64748b;
  font-size: 13px;
}

.comment-alert {
  margin-bottom: 12px;
}

.comment-content {
  color: #0f172a;
  line-height: 1.6;
  word-break: break-word;
}

.comment-meta {
  display: flex;
  gap: 12px;
  margin-top: 6px;
  color: #94a3b8;
  font-size: 12px;
}

.table-meta {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  color: #7b8494;
  font-size: 13px;
  flex-wrap: wrap;
}

.board-table :deep(th.el-table__cell) {
  background: #f8fbff;
  color: #4b5563;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}

@media (max-width: 768px) {
  .page-title {
    font-size: 24px;
  }

  .query-form :deep(.el-form-item) {
    display: flex;
    margin-right: 0;
    margin-bottom: 12px;
  }

  .query-form :deep(.el-form-item__label) {
    padding-bottom: 6px;
  }

  .query-form :deep(.el-form-item__content) {
    width: 100%;
  }

  .query-form :deep(.el-input),
  .query-form :deep(.el-select),
  .query-form :deep(.el-button) {
    width: 100%;
  }

  .summary-header {
    flex-direction: column;
    align-items: flex-start;
  }

  .summary-grid,
  .dimension-summary {
    grid-template-columns: 1fr;
  }

  .table-meta {
    justify-content: flex-start;
  }

  .board-table {
    font-size: 12px;
  }

  .pagination-wrap {
    justify-content: flex-start;
    overflow-x: auto;
  }
}
</style>
