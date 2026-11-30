<script setup lang="ts">
import { House, Search, User } from '@element-plus/icons-vue';
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

const route = useRoute();
const router = useRouter();

const tabs = [
  { label: '首页', routeName: 'wx-home', icon: House },
  { label: '发现', routeName: 'wx-discover', icon: Search },
  { label: '我的', routeName: 'wx-me', icon: User },
];

const activeName = computed(() => {
  if (route.name === 'wx-shop-detail') {
    return 'wx-discover';
  }
  return String(route.name ?? 'wx-home');
});

function openTab(routeName: string) {
  if (activeName.value === routeName) {
    return;
  }
  router.push({ name: routeName });
}
</script>

<template>
  <nav class="wx-tabbar">
    <button
      v-for="tab in tabs"
      :key="tab.routeName"
      type="button"
      class="wx-tabbar__item"
      :class="{ 'is-active': activeName === tab.routeName }"
      @click="openTab(tab.routeName)"
    >
      <component :is="tab.icon" class="wx-tabbar__icon" />
      <span>{{ tab.label }}</span>
    </button>
  </nav>
</template>

<style scoped lang="scss">
.wx-tabbar {
  position: absolute;
  right: 12px;
  bottom: 12px;
  left: 12px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
  padding: 10px;
  border-radius: 24px;
  background: rgba(14, 19, 27, 0.92);
  box-shadow: 0 22px 44px rgba(9, 15, 23, 0.28);
  z-index: 4;
  backdrop-filter: blur(14px);
}

.wx-tabbar__item {
  display: grid;
  gap: 6px;
  justify-items: center;
  padding: 10px 6px 8px;
  border: 0;
  border-radius: 18px;
  background: transparent;
  color: rgba(255, 255, 255, 0.62);
  font: inherit;
  font-size: 12px;
  font-weight: 600;
}

.wx-tabbar__item.is-active {
  color: #fff;
  background: linear-gradient(135deg, rgba(255, 107, 53, 0.96), rgba(53, 120, 255, 0.92));
}

.wx-tabbar__icon {
  width: 18px;
  height: 18px;
}
</style>
