import request from '../utils/request'

export function getSystemHealth() {
  return request({ url: '/system/health', method: 'get' })
}

export function getSystemMetrics() {
  return request({ url: '/system/metrics', method: 'get' })
}

export function getSystemErrors(limit = 20) {
  return request({ url: '/system/errors', method: 'get', params: { limit } })
}
