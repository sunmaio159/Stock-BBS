import axios from 'axios'
import { ElMessage } from 'element-plus'

const TOKEN_KEY = 'stock_bbs_token'
const REFRESH_TOKEN_KEY = 'stock_bbs_refresh_token'
const USER_KEY = 'stock_bbs_user'

export function getStoredToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function getStoredRefreshToken() {
  return localStorage.getItem(REFRESH_TOKEN_KEY) || ''
}

export function getStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

export function saveAuth(payload = {}) {
  localStorage.setItem(TOKEN_KEY, payload.token || '')
  localStorage.setItem(REFRESH_TOKEN_KEY, payload.refreshToken || '')
  localStorage.setItem(USER_KEY, JSON.stringify({
    username: payload.username,
    displayName: payload.displayName,
    roleName: payload.roleName,
    status: payload.status,
  }))
}

export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(REFRESH_TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

// 登录重定向处理器（由 main.js 注册为 router.push，避免 SPA 状态丢失）
let _redirectToLogin = () => { window.location.href = '/login' }
export function setLoginRedirect(fn) { _redirectToLogin = fn }

// ========== 请求缓存 ==========
const cache = new Map()
const DEFAULT_CACHE_TTL_MS = 60_000 // 60 秒

function getCacheKey(config) {
  const params = config.params
    ? JSON.stringify(config.params)
    : ''
  return `${config.method}:${config.url}:${params}`
}

function clearExpiredCaches() {
  const now = Date.now()
  for (const [key, entry] of cache) {
    if (now - entry.time >= entry.ttl) {
      cache.delete(key)
    }
  }
}

// 定时清理过期缓存
setInterval(clearExpiredCaches, 30_000)

// ========== Token 自动刷新 ==========
let isRefreshing = false
let refreshSubscribers = []

function onRefreshed(token) {
  refreshSubscribers.forEach(cb => cb(token))
  refreshSubscribers = []
}

function addRefreshSubscriber(cb) {
  refreshSubscribers.push(cb)
}

async function refreshToken() {
  const refreshToken = getStoredRefreshToken()
  if (!refreshToken) return null

  try {
    const res = await axios.post('/api/auth/refresh', { refreshToken })
    const data = res.data?.data || res.data
    if (data?.token) {
      saveAuth({
        token: data.token,
        refreshToken: data.refreshToken || refreshToken,
        username: data.username,
        displayName: data.displayName,
        roleName: data.roleName,
        status: data.status,
      })
      return data.token
    }
  } catch (e) {
    // refresh failed
  }
  return null
}

// ========== 请求拦截器 ==========
request.interceptors.request.use((config) => {
  const token = getStoredToken()
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }

  // GET 请求缓存
  if (config.method === 'get' && config.cache !== false) {
    const cacheKey = getCacheKey(config)
    const ttl = config.cacheTtl || DEFAULT_CACHE_TTL_MS
    const entry = cache.get(cacheKey)
    if (entry && Date.now() - entry.time < ttl) {
      return Promise.resolve({ ...config, __cached__: true, _data: entry.data })
    }
  }
  return config
})

// ========== 响应拦截器 ==========
request.interceptors.response.use(
  (response) => {
    // 缓存命中，直接返回
    if (response.config.__cached__) {
      return response.config._data
    }
    // 缓存成功响应
    if (response.config.method === 'get' && response.config.cache !== false) {
      const cacheKey = getCacheKey(response.config)
      cache.set(cacheKey, {
        data: response.data,
        time: Date.now(),
        ttl: response.config.cacheTtl || DEFAULT_CACHE_TTL_MS,
      })
    }

    // 处理 ApiResponse 格式：{ code, errorCode, message, data, requestId }
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 200) {
        return body.data !== undefined ? body.data : body
      }
      // 业务错误（code != 200 但 HTTP 200）
      const errMsg = body.message || '请求失败'
      const reqId = body.requestId ? ` [${body.requestId}]` : ''
      ElMessage.error(`${errMsg}${reqId}`)
      return Promise.reject(new Error(errMsg))
    }

    return response.data
  },
  async (error) => {
    const status = error.response?.status
    const body = error.response?.data
    const requestId = error.response?.headers?.['x-request-id'] || body?.requestId || ''
    const reqIdTag = requestId ? ` [${requestId}]` : ''

    // 401: 尝试自动刷新 token
    if (status === 401) {
      if (!isRefreshing) {
        isRefreshing = true
        const newToken = await refreshToken()
        isRefreshing = false
        if (newToken) {
          onRefreshed(newToken)
          // 重试原始请求
          error.response.config.headers.Authorization = `Bearer ${newToken}`
          return request(error.response.config)
        }
      } else {
        // 等待刷新完成后重试
        return new Promise((resolve) => {
          addRefreshSubscriber((token) => {
            error.response.config.headers.Authorization = `Bearer ${token}`
            resolve(request(error.response.config))
          })
        })
      }
      // 刷新失败，清除认证并跳转登录
      clearAuth()
      if (window.location.pathname !== '/login') {
        _redirectToLogin()
      }
      ElMessage.error(`登录已过期，请重新登录${reqIdTag}`)
      return Promise.reject(error)
    }

    // 403: 无权限
    if (status === 403) {
      const msg = body?.message || '无权限访问该资源'
      ElMessage.error(`${msg}${reqIdTag}`)
      return Promise.reject(error)
    }

    // 404: 资源不存在
    if (status === 404) {
      const msg = body?.message || '请求的资源不存在'
      ElMessage.warning(`${msg}${reqIdTag}`)
      return Promise.reject(error)
    }

    // 429: 请求过于频繁
    if (status === 429) {
      ElMessage.warning(`请求过于频繁，请稍后再试${reqIdTag}`)
      return Promise.reject(error)
    }

    // 其他错误
    const msg = body?.message || body?.error || error.message || '请求失败'
    if (!error.handled) {
      ElMessage.error(`${msg}${reqIdTag}`)
    }
    return Promise.reject(error)
  }
)

export default request
