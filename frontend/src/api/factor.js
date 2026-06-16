import request from '../utils/request'

export function getFactorRank(factor = 'total_score', tradeDate = '', limit = 50) {
  return request({ url: '/factors/rank', method: 'get', params: { factor, tradeDate, limit } })
}

export function getLatestFactor(code) {
  return request({ url: `/factors/${code}/daily`, method: 'get' })
}

export function calculateDailyFactors(codes = []) {
  return request({ url: '/factors/calc/daily', method: 'post', data: { codes } })
}
