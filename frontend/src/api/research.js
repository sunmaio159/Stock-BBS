import request from '../utils/request'

export function getResearchOverview(code = '600519') {
  return request({ url: `/research/overview/${code}`, method: 'get' })
}

export function getFinanceSummary(code = '600519') {
  return request({ url: `/finance/${code}/summary`, method: 'get' })
}

export function getFinanceValuation(code = '600519') {
  return request({ url: `/finance/${code}/valuation`, method: 'get' })
}

export function getCapitalFlow(code = '600519') {
  return request({ url: `/capital/${code}/flow`, method: 'get' })
}

export function getNorthboundRank(limit = 20) {
  return request({ url: '/capital/northbound/rank', method: 'get', params: { limit } })
}

export function getEventsTimeline(code = '600519', limit = 20) {
  return request({ url: `/events/${code}/timeline`, method: 'get', params: { limit } })
}

export function searchNews(keyword = '', limit = 20) {
  return request({ url: '/news/search', method: 'get', params: { keyword, limit } })
}

export function getOpinionTopics(code = '600519') {
  return request({ url: `/opinion/${code}/topics`, method: 'get' })
}

export function getBullBear(code = '600519') {
  return request({ url: `/opinion/${code}/bull-bear`, method: 'get' })
}

export function reanalyzeSentiment(code = '600519') {
  return request({ url: '/sentiment/reanalyze', method: 'post', params: { code } })
}

export function getBacktestTasks(limit = 20) {
  return request({ url: '/backtest/tasks', method: 'get', params: { limit } })
}

export function runBacktest(data = {}) {
  return request({ url: '/backtest/run', method: 'post', data })
}

export function getAgentReports(code = '', limit = 20) {
  return request({ url: '/agent/reports', method: 'get', params: { code, limit } })
}

export function generateStockReport(code = '600519') {
  return request({ url: `/agent/report/stock/${code}`, method: 'post' })
}

export function generateWatchlistReport() {
  return request({ url: '/agent/report/watchlist', method: 'post' })
}

export function pushWechatReport(reportCode = '') {
  return request({ url: '/agent/push/wechat', method: 'post', data: { reportCode } })
}

export function getAgentTasks(limit = 20) {
  return request({ url: '/agent/tasks', method: 'get', params: { limit } })
}

export function runAgentTask(taskCode) {
  return request({ url: `/agent/tasks/${taskCode}/run`, method: 'post' })
}

export function getAgentPushLogs(limit = 20) {
  return request({ url: '/agent/push/logs', method: 'get', params: { limit } })
}

export function getAdminUsers(limit = 20) {
  return request({ url: '/admin/users', method: 'get', params: { limit } })
}

export function getAdminLogs(limit = 50) {
  return request({ url: '/admin/logs', method: 'get', params: { limit } })
}
