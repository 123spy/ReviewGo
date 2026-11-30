<script setup lang="ts">
import { computed } from 'vue';
import { RouterLink, RouterView, useRoute } from 'vue-router';
import { useAuthStore } from '@/stores/auth';

const route = useRoute();
const authStore = useAuthStore();

const navItems = [
  { label: '首页', name: 'home' },
  { label: '发现店铺', name: 'discover' },
  { label: '我的空间', name: 'me' },
];

const displayName = computed(
  () => authStore.currentUser?.userName || authStore.currentUser?.userAccount || authStore.currentUser?.userPhone || '登录',
);
</script>

<template>
  <div class="h5-app">
    <header class="h5-site-header">
      <div class="h5-site-header__inner">
        <RouterLink :to="{ name: 'home' }" class="h5-brand">
          <span class="h5-brand__mark">Q</span>
          <span class="h5-brand__copy">
            <strong>去哪评</strong>
            <span>发现附近值得去的店</span>
          </span>
        </RouterLink>

        <nav class="h5-site-nav">
          <RouterLink
            v-for="item in navItems"
            :key="item.name"
            :to="{ name: item.name }"
            class="h5-site-nav__link"
            :class="{ 'is-active': route.name === item.name }"
          >
            {{ item.label }}
          </RouterLink>
        </nav>

        <div class="h5-site-header__actions">
          <RouterLink v-if="authStore.isLoggedIn" :to="{ name: 'me' }" class="h5-header-user">
            <img
              v-if="authStore.currentUser?.avatar"
              :src="authStore.currentUser.avatar"
              :alt="displayName"
            />
            <span v-else class="h5-header-user__avatar">{{ String(displayName).slice(0, 1) }}</span>
            <span>{{ displayName }}</span>
          </RouterLink>
          <RouterLink v-else :to="{ name: 'login' }" class="h5-primary-button" style="padding: 12px 18px">
            登录 / 注册
          </RouterLink>
        </div>
      </div>
    </header>

    <main class="h5-main">
      <RouterView />
    </main>

    <footer class="h5-site-footer">
      去哪评 Web 版，保留店铺发现、优惠券、收藏与手机号验证码登录能力。
    </footer>
  </div>
</template>
