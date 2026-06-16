import request from '../utils/request'

export function getMarketOverview(limit = 50) {
  return request({ url: '/market/overview', method: 'get', params: { limit } })
}

export function getQuote(code) {
  return request({ url: `/market/quote/${code}`, method: 'get' })
}

export function getQuotes(codes = []) {
  return request({ url: '/market/quotes', method: 'get', params: { codes } })
}

export function getKline(code, limit = 120) {
  return request({ url: `/market/kline/${code}`, method: 'get', params: { limit } })
}

export function collectMarketQuotes(codes = []) {
  return request({ url: '/market/collect', method: 'post', data: { codes } })
}

export function collectKline(code, limit = 120) {
  return request({ url: `/market/kline/${code}/collect`, method: 'post', params: { limit } })
}
