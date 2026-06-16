<template>
  <div class="common-loading-wrapper" :class="{ 'is-loading': loading, 'is-error': !!error }">
    <!-- 加载态 -->
    <div v-if="loading" class="loading-state">
      <el-skeleton :rows="rows" animated />
      <div v-if="loadingText" class="loading-text">{{ loadingText }}</div>
    </div>

    <!-- 错误态 -->
    <el-alert
      v-else-if="error"
      :type="errorType"
      :title="error"
      show-icon
      :closable="closable"
      @close="handleClose"
      class="error-state"
    />

    <!-- 数据态 -->
    <template v-else>
      <slot />
    </template>
  </div>
</template>

<script setup>
const props = defineProps({
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  errorType: { type: String, default: 'error' },
  closable: { type: Boolean, default: true },
  rows: { type: Number, default: 3 },
  loadingText: { type: String, default: '' },
})

const emit = defineEmits(['clear-error'])

function handleClose() {
  emit('clear-error')
}
</script>

<style scoped>
.common-loading-wrapper.is-loading {
  opacity: 0.7;
  pointer-events: none;
}
.loading-text {
  margin-top: 12px;
  color: #94a3b8;
  font-size: 14px;
}
.error-state {
  margin-bottom: 18px;
}
</style>
