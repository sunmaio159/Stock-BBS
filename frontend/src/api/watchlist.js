import request from '../utils/request'

// 获取自选股列表
export function getWatchlist(group = '') {
  return request.get('/api/watchlist', { params: { group } })
}

// 添加自选股
export function addWatchlist(data) {
  return request.post('/api/watchlist', data)
}

// 删除自选股
export function removeWatchlist(id) {
  return request.delete(`/api/watchlist/${id}`)
}

// 更新自选股设置
export function updateWatchlist(id, data) {
  return request.put(`/api/watchlist/${id}`, data)
}

// 获取自选股实时行情
export function getWatchlistQuotes() {
  return request.get('/api/watchlist/quotes')
}

// 获取提醒日志
export function getWatchlistAlerts(limit = 50) {
  return request.get('/api/watchlist/alerts', { params: { limit } })
}

// 标记提醒为已读
export function markAlertRead(alertId) {
  return request.put(`/api/watchlist/alerts/${alertId}/read`)
}

// 获取分组列表
export function getWatchlistGroups() {
  return request.get('/api/watchlist/groups')
}
