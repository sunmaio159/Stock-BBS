<template>
  <div class="stat-card">
    <div class="stat-card__label">{{ label }}</div>
    <div class="stat-card__value" :class="valueClass">
      <slot>{{ value }}</slot>
    </div>
    <div v-if="subLabel" class="stat-card__sub">{{ subLabel }}</div>
  </div>
</template>

<script setup>
defineProps({
  label: { type: String, default: '' },
  value: { type: [String, Number], default: '' },
  subLabel: { type: String, default: '' },
  valueClass: { type: String, default: '' },
})
</script>

<style scoped>
.stat-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.stat-card__label {
  font-size: 12px;
  color: #64748b;
}
.stat-card__value {
  font-size: 20px;
  font-weight: 700;
  color: #0f172a;
}
.stat-card__sub {
  font-size: 12px;
  color: #94a3b8;
}
</style>
