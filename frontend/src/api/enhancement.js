import request from '../utils/request'

export function getFallbackPlan(businessType = 'MARKET_QUOTE') {
  return request({ url: `/sources/fallback-plan/${businessType}`, method: 'get' })
}

export function runFallback(data = {}) {
  return request({ url: '/sources/fallback-run', method: 'post', data })
}

export function getSectors(limit = 50) {
  return request({ url: '/sectors', method: 'get', params: { limit } })
}

export function getHotSectors(limit = 20) {
  return request({ url: '/sectors/rank/hot', method: 'get', params: { limit } })
}

export function getSectorStocks(sectorCode) {
  return request({ url: `/sectors/${sectorCode}/stocks`, method: 'get' })
}

export function industryChain(themeCode) {
  return request({ url: `/industry-chain/${themeCode}`, method: 'get' })
}

export function getThemeRotation(limit = 20) {
  return request({ url: '/themes/rotation', method: 'get', params: { limit } })
}

export function getCapitalRank(limit = 20) {
  return request({ url: '/capital/rank', method: 'get', params: { limit } })
}

export function getCapitalAbnormal(limit = 20) {
  return request({ url: '/capital/abnormal', method: 'get', params: { limit } })
}

export function getLhbDaily(limit = 20) {
  return request({ url: '/lhb/daily', method: 'get', params: { limit } })
}

export function getLimitUpToday(limit = 20) {
  return request({ url: '/limit-up/today', method: 'get', params: { limit } })
}

export function getLatestNews(limit = 20) {
  return request({ url: '/news/latest', method: 'get', params: { limit } })
}

export function getLatestEvents(limit = 20) {
  return request({ url: '/events/latest', method: 'get', params: { limit } })
}

export function scoreEvents() {
  return request({ url: '/events/score', method: 'post' })
}

export function extractEvents() {
  return request({ url: '/events/extract', method: 'post' })
}

export function getFactorDefinitions(limit = 50) {
  return request({ url: '/factors/definitions', method: 'get', params: { limit } })
}

export function getFactorRanks(factorCode = 'total_score', limit = 50) {
  return request({ url: '/factors/rank', method: 'get', params: { factor: factorCode, limit } })
}

export function getFactorIc(factorCode = 'total_score', limit = 50) {
  return request({ url: '/factors/history', method: 'get', params: { factorCode, limit } })
}

export function evaluateFactor(factorCode = 'total_score') {
  return request({ url: '/factors/evaluate', method: 'post', data: { factorCode } })
}

export function getStrategies(limit = 20) {
  return request({ url: '/strategies', method: 'get', params: { limit } })
}

export function saveStrategy(data = {}) {
  return request({ url: '/strategies', method: 'post', data })
}

export function getEquityCurve(taskCode = 'BT_HOT_TREND_SAMPLE', limit = 200) {
  return request({ url: `/backtests/${taskCode}/equity-curve`, method: 'get', params: { limit } })
}

export function compareBacktests(taskCodes = []) {
  return request({ url: '/backtests/compare', method: 'post', data: { taskCodes } })
}

export function getAgentRunLogs(limit = 20) {
  return request({ url: '/agent/run-logs', method: 'get', params: { limit } })
}

export function renderAgentReport(reportCode) {
  return request({ url: `/agent/reports/${reportCode}/render`, method: 'post' })
}

export function searchDocuments(keyword = '', limit = 20) {
  return request({ url: '/search', method: 'get', params: { keyword, limit } })
}

export function getSearchTrends(limit = 20) {
  return request({ url: '/search/trends', method: 'get', params: { limit } })
}

export function rebuildSearch() {
  return request({ url: '/search/reindex', method: 'post' })
}

export function knowledgeQuery(keyword = '', limit = 20) {
  return request({ url: '/knowledge/query', method: 'get', params: { keyword, limit } })
}

export function getRoles() {
  return request({ url: '/admin/roles', method: 'get' })
}

export function getPermissions() {
  return request({ url: '/admin/permissions', method: 'get' })
}

export function getAdminAuditLogs(limit = 50) {
  return request({ url: '/admin/audit-logs', method: 'get', params: { limit } })
}

export function getSecrets(limit = 20) {
  return request({ url: '/admin/secrets', method: 'get', params: { limit } })
}
