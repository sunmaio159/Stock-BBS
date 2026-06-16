import request from '../utils/request'

export function login(username, password) {
  return request({ url: '/auth/login', method: 'post', data: { username, password } })
}

export function refreshToken(refreshTokenValue) {
  return request({ url: '/auth/refresh', method: 'post', data: { refreshToken: refreshTokenValue } })
}

export function logout() {
  return request({ url: '/auth/logout', method: 'post' })
}

export function getCurrentUser() {
  return request({ url: '/auth/me', method: 'get' })
}
