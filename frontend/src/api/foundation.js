import request from '../utils/request'

export function getSources() {
  return request({ url: '/sources', method: 'get' })
}

export function testSource(id) {
  return request({ url: `/sources/${id}/test`, method: 'post' })
}

export function enableSource(id) {
  return request({ url: `/sources/${id}/enable`, method: 'post' })
}

export function disableSource(id) {
  return request({ url: `/sources/${id}/disable`, method: 'post' })
}

export function getSourceHealth() {
  return request({ url: '/sources/health', method: 'get' })
}

export function getSourceCallLogs(limit = 50) {
  return request({ url: '/sources/call-logs', method: 'get', params: { limit } })
}

export function getTodayCalendar() {
  return request({ url: '/calendar/today', method: 'get' })
}

export function getTradeDays(limit = 30) {
  return request({ url: '/calendar/trade-days', method: 'get', params: { limit } })
}

export function syncCalendar() {
  return request({ url: '/calendar/sync', method: 'post' })
}

export function getMetadataTables() {
  return request({ url: '/metadata/tables', method: 'get' })
}

export function getMetadataIndicators() {
  return request({ url: '/metadata/indicators', method: 'get' })
}

export function getQualityIssues(limit = 50) {
  return request({ url: '/quality/issues', method: 'get', params: { limit } })
}

export function createBackfillTask(data = {}) {
  return request({ url: '/data/backfill', method: 'post', data })
}

export function createRecalcTask(data = {}) {
  return request({ url: '/data/recalc', method: 'post', data })
}

export function runBackup() {
  return request({ url: '/backup/run', method: 'post' })
}

export function getBackupRecords(limit = 20) {
  return request({ url: '/backup/records', method: 'get', params: { limit } })
}

export function getAgentTemplates(limit = 20) {
  return request({ url: '/agent/templates', method: 'get', params: { limit } })
}
