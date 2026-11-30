<script setup lang="ts">
defineProps<{
  title: string;
  value: string;
  description?: string;
  accent?: string;
}>();
</script>

<template>
  <div class="metric-card hover-float" :style="{ '--metric-accent': accent || '#d96533' }">
    <div class="metric-card__top">
      <span class="metric-card__title">{{ title }}</span>
      <span class="metric-card__pulse" />
    </div>
    <div class="metric-card__value">{{ value }}</div>
    <div class="metric-card__description">{{ description || '查看当前页面里最关键的一项业务数据。' }}</div>
  </div>
</template>

<style scoped lang="scss">
.metric-card {
  position: relative;
  overflow: hidden;
  padding: 24px;
  border-radius: var(--radius-lg);
  background:
    radial-gradient(circle at top right, rgba(255, 255, 255, 0.92), rgba(255, 252, 248, 0.68)),
    linear-gradient(160deg, rgba(255, 255, 255, 0.86), rgba(250, 241, 235, 0.78));
  border: 1px solid rgba(193, 181, 176, 0.42);
  box-shadow: 0 18px 42px rgba(29, 24, 21, 0.08);
}

.metric-card::after {
  content: '';
  position: absolute;
  inset: auto -28px -56px auto;
  width: 128px;
  height: 128px;
  border-radius: 50%;
  background: radial-gradient(circle, color-mix(in srgb, var(--metric-accent) 26%, white), transparent 70%);
}

.metric-card__top {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.metric-card__title {
  color: #7c6860;
  font-size: 12px;
  letter-spacing: 0.16em;
  text-transform: uppercase;
}

.metric-card__pulse {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--metric-accent);
  box-shadow: 0 0 0 8px color-mix(in srgb, var(--metric-accent) 18%, transparent);
}

.metric-card__value {
  position: relative;
  z-index: 1;
  margin-top: 18px;
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 38px;
  line-height: 1;
}

.metric-card__description {
  position: relative;
  z-index: 1;
  margin-top: 14px;
  color: #776a64;
  font-size: 14px;
  line-height: 1.7;
}
</style>
