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
  <div class="h5-section-header">
    <div>
      <h2 class="h5-section-title">{{ title }}</h2>
      <p v-if="caption" class="h5-section-copy">{{ caption }}</p>
    </div>
    <button v-if="actionText" type="button" class="h5-section-header__action" @click="emit('action')">
      {{ actionText }}
    </button>
  </div>
</template>

<style scoped lang="scss">
.h5-section-header {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
}

.h5-section-header__action {
  border: 0;
  padding: 0;
  background: transparent;
  color: var(--h5-accent);
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
}

@media (max-width: 640px) {
  .h5-section-header {
    align-items: start;
    flex-direction: column;
  }
}
</style>
