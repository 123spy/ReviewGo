<script setup lang="ts">
defineProps<{
  title: string;
  caption?: string;
  actionText?: string;
}>();

const emit = defineEmits<{
  action: [];
}>();
</script>

<template>
  <div class="wx-section-header">
    <div>
      <h2 class="wx-section-title">{{ title }}</h2>
      <p v-if="caption" class="wx-section-copy">{{ caption }}</p>
    </div>
    <button v-if="actionText" type="button" class="wx-section-header__action" @click="emit('action')">
      {{ actionText }}
    </button>
  </div>
</template>

<style scoped lang="scss">
.wx-section-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}

.wx-section-header__action {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--wx-accent);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
}
</style>
