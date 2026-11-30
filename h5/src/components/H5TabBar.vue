<script setup lang="ts">
import { House, Search, User } from '@element-plus/icons-vue';
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

const route = useRoute();
const router = useRouter();

const tabs = [
  { label: '首页', routeName: 'home', icon: House },
  { label: '发现', routeName: 'discover', icon: Search },
  { label: '我的', routeName: 'me', icon: User },
];

const activeName = computed(() => {
  if (route.name === 'shop-detail') {
    return 'discover';
  }
  return String(route.name ?? 'home');
});

function openTab(routeName: string) {
  if (activeName.value === routeName) {
    return;
  }
  router.push({ name: routeName });
}
</script>

<template>
  <nav class="h5-tabbar">
    <button
      v-for="tab in tabs"
      :key="tab.routeName"
      type="button"
      class="h5-tabbar__item"
      :class="{ 'is-active': activeName === tab.routeName }"
      @click="openTab(tab.routeName)"
    >
      <component :is="tab.icon" class="h5-tabbar__icon" />
      <span>{{ tab.label }}</span>
    </button>
  </nav>
</template>

<style scoped lang="scss">
.h5-tabbar {
  position: fixed;
  left: 50%;
  bottom: calc(env(safe-area-inset-bottom) + 12px);
  z-index: 10;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  width: min(calc(100vw - 24px), 448px);
  padding: 10px;
  transform: translateX(-50%);
  border-radius: 24px;
  background: rgba(13, 19, 30, 0.92);
  box-shadow: 0 24px 48px rgba(9, 16, 26, 0.28);
  backdrop-filter: blur(14px);
}

.h5-tabbar__item {
  display: grid;
  justify-items: center;
  gap: 6px;
  padding: 10px 6px 8px;
  border: 0;
  border-radius: 18px;
  background: transparent;
  color: rgba(255, 255, 255, 0.62);
  font-size: 12px;
  font-weight: 600;
}

.h5-tabbar__item.is-active {
  background: linear-gradient(135deg, rgba(255, 111, 60, 0.98), rgba(47, 118, 255, 0.92));
  color: #fff;
}

.h5-tabbar__icon {
  width: 18px;
  height: 18px;
}
</style>
