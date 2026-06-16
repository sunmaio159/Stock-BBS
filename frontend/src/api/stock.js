import request from '../utils/request'

export function searchStocks(keyword = '', limit = 50) {
  return request({ url: '/stocks', method: 'get', params: { keyword, limit } })
}

export function importStocks(stocks) {
  return request({ url: '/stocks/import', method: 'post', data: stocks })
}

export function getWatchlists() {
  return request({ url: '/stocks/watchlists', method: 'get' })
}

export function addWatchlistItem(groupId, stockCode) {
  return request({ url: `/stocks/watchlists/${groupId}/items`, method: 'post', data: { stockCode } })
}

export function deleteWatchlistItem(groupId, stockCode) {
  return request({ url: `/stocks/watchlists/${groupId}/items/${stockCode}`, method: 'delete' })
}

export function deleteStock(stockCode) {
  return request({ url: `/stocks/${stockCode}`, method: 'delete', params: { confirm: true } })
}
