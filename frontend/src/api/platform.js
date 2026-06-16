import request from '../utils/request'

export function getStockProfile(code) {
  return request({ url: `/platform/profile/${code}`, method: 'get' })
}

export function getHotRank(days = 1, limit = 20) {
  return request({ url: '/platform/hot-rank', method: 'get', params: { days, limit } })
}

export function getCollectHealth(limit = 20) {
  return request({ url: '/platform/collect-health', method: 'get', params: { limit } })
}

export function getAlerts(status = 'OPEN', limit = 50) {
  return request({ url: '/platform/alerts', method: 'get', params: { status, limit } })
}

export function scanAlerts() {
  return request({ url: '/platform/alerts/scan', method: 'post' })
}

export function getAlertRules() {
  return request({ url: '/platform/alerts/rules', method: 'get' })
}

export function updateAlertRule(id, rule) {
  return request({ url: `/platform/alerts/rules/${id}`, method: 'put', data: rule })
}

export function toggleAlertRule(id, enabled) {
  return request({ url: `/platform/alerts/rules/${id}/toggle`, method: 'post', data: { enabled } })
}
