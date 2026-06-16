import request from '../utils/request'

export function runDataQualityCheck() {
  return request({ url: '/data-quality/check', method: 'post' })
}

export function getDataQualityResults(status = '', limit = 100) {
  return request({ url: '/data-quality/results', method: 'get', params: { status, limit } })
}

export function getDataQualitySummary() {
  return request({ url: '/data-quality/summary', method: 'get' })
}
