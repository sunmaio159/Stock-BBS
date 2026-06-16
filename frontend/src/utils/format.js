/**
 * 公共格式化工具函数
 * 统一管理项目中的格式化逻辑，避免在各组件中重复定义
 */

export function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ')
}

export function formatPct(value) {
  if (value === null || value === undefined || value === '') return '-'
  return `${Number(value).toFixed(2)}%`
}

export function formatNumber(value) {
  if (value === null || value === undefined || value === '') return '-'
  return Number(value).toFixed(2).replace(/\.00$/, '')
}

export function formatMoney(value) {
  const number = Number(value || 0)
  if (!number) return '-'
  if (Math.abs(number) >= 100000000) return `${(number / 100000000).toFixed(2)}亿`
  if (Math.abs(number) >= 10000) return `${(number / 10000).toFixed(2)}万`
  return number.toFixed(2)
}

export function formatAmount(value) {
  const number = Number(value || 0)
  if (!number) return '-'
  if (number >= 100000000) return `${(number / 100000000).toFixed(2)} 亿`
  if (number >= 10000) return `${(number / 10000).toFixed(2)} 万`
  return number.toFixed(0)
}

export function changeClass(value) {
  const number = Number(value || 0)
  if (number > 0) return 'up'
  if (number < 0) return 'down'
  return ''
}

export function isPositive(value) {
  return Number(value || 0) > 0
}

export function isNegative(value) {
  return Number(value || 0) < 0
}
