import request from '../utils/request'

export function getScreenerStrategies() {
  return request({ url: '/screener/strategies', method: 'get' })
}

export function runScreener(strategyId) {
  return request({ url: '/screener/run', method: 'post', data: { strategyId } })
}

export function getScreenerResults(strategyId = null, limit = 100) {
  const params = { limit }
  if (strategyId !== null && strategyId !== undefined && strategyId !== '') {
    params.strategyId = strategyId
  }
  return request({ url: '/screener/results', method: 'get', params })
}

export function getTodayOpportunities(limit = 100) {
  return request({ url: '/screener/opportunities/today', method: 'get', params: { limit } })
}
