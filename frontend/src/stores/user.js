/**
 * 用户状态管理 (Pinia Store)
 * 管理登录态、用户信息、Token 生命周期
 */
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login as apiLogin, logout as apiLogout, getCurrentUser as apiGetCurrentUser } from '../api/auth'
import { saveAuth, clearAuth, getStoredUser, getStoredToken } from '../utils/request'

export const useUserStore = defineStore('user', () => {
  const user = ref(getStoredUser())
  const loading = ref(false)

  const isLoggedIn = computed(() => !!getStoredToken())
  const token = computed(() => getStoredToken())
  const username = computed(() => user.value?.username || '')
  const displayName = computed(() => user.value?.displayName || user.value?.username || '')
  const roleName = computed(() => user.value?.roleName || 'READONLY')

  function hasRole(...roles) {
    return roles.includes(roleName.value)
  }

  async function fetchUser() {
    try {
      user.value = await apiGetCurrentUser()
      return user.value
    } catch {
      user.value = getStoredUser()
      return user.value
    }
  }

  async function login(username, password) {
    loading.value = true
    try {
      const result = await apiLogin(username, password)
      saveAuth(result)
      user.value = result
      return result
    } finally {
      loading.value = false
    }
  }

  async function logout() {
    try {
      await apiLogout()
    } catch {
      // ignore logout API errors
    }
    clearAuth()
    user.value = null
  }

  return {
    user, loading,
    isLoggedIn, token, username, displayName, roleName,
    hasRole, fetchUser, login, logout
  }
})
