/**
 * 应用全局状态 (Pinia Store)
 * 管理视口尺寸、移动端状态等全局应用状态
 */
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { MOBILE_BREAKPOINT } from '../constants'

export const useAppStore = defineStore('app', () => {
  const viewportWidth = ref(window.innerWidth)
  const isMobile = computed(() => viewportWidth.value <= MOBILE_BREAKPOINT)

  function updateViewport() {
    viewportWidth.value = window.innerWidth
  }

  function isBelow(breakpoint) {
    return viewportWidth.value <= breakpoint
  }

  return { viewportWidth, isMobile, updateViewport, isBelow }
})
