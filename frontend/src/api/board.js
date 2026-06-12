import request from '../utils/request'

export function getOverview(code) {
 return request({ url: `/posts/${code}`, method: 'get' })
}

export function getOverviewBatch(codes) {
 return request({ url: '/posts/overview-batch', method: 'post', data: codes })
}

export function getPostList(params) {
  return request({ url: '/posts', method: 'get', params })
}

export function crawlPosts(payload) {
  return request({ url: '/posts/crawl', method: 'post', data: payload })
}

export function getMonitoredCodes() {
  return request({ url: '/config/stocks/codes', method: 'get' })
}

export function getSentimentHistory(code, days = 7) {
  return request({ url: `/posts/${code}/sentiment/history`, method: 'get', params: { days } })
}

export function getAllStockConfigs(isMonitor = 1) {
  return request({ url: '/config/stocks', method: 'get', params: { isMonitor } })
}

export function updateStockConfig(config) {
  return request({ url: '/config/stocks', method: 'put', data: config })
}

export function addStockConfigs(configs) {
  return request({ url: '/config/stocks', method: 'post', data: configs })
}

export function deleteStockConfig(code) {
  return request({ url: `/config/stocks/${code}`, method: 'delete' })
}

export function getPostComments(postFid) {
  return request({ url: `/comments/post/${postFid}`, method: 'get' })
}

export function getPostCommentCount(postFid) {
  return request({ url: `/comments/post/${postFid}/count`, method: 'get' })
}

export function crawlPostComments(postFid, stockCode) {
  return request({ url: `/comments/crawl/post/${postFid}`, method: 'post', params: { stockCode } })
}

export function getCollectLogs(limit = 10) {
  return request({ url: '/config/collect-logs', method: 'get', params: { limit } })
}
