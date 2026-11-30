<script setup lang="ts">
import { computed } from 'vue';
import { ElMessageBox } from 'element-plus';
import { useRoute, useRouter } from 'vue-router';
import AppLogo from '@/components/common/AppLogo.vue';
import { useAuthStore } from '@/stores/auth';
import { ROLE_OPTIONS } from '@/utils/constants';
import { resolveOption } from '@/utils/format';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();

const navItems = [
  { label: '首页', to: '/' },
  { label: '找店', to: '/shops' },
];

const currentUser = computed(() => authStore.currentUser);
const currentRoleLabel = computed(() => resolveOption(ROLE_OPTIONS, currentUser.value?.userRole).label);
const canVisitManager = computed(() => ['manager', 'admin'].includes(currentUser.value?.userRole || ''));
const canVisitAdmin = computed(() => currentUser.value?.userRole === 'admin');

function isActive(path: string) {
  if (path === '/') {
    return route.path === '/';
  }
  return route.path === path || route.path.startsWith(`${path}/`);
}

async function handleLogout() {
  await ElMessageBox.confirm('确认退出当前账号吗？', '退出登录', {
    type: 'warning',
    confirmButtonText: '退出登录',
    cancelButtonText: '取消',
  });
  await authStore.logout();
  await router.push('/');
}
</script>

<template>
  <div class="public-layout">
    <header class="site-header">
      <div class="container site-header__inner">
        <router-link class="site-header__brand" to="/">
          <AppLogo />
        </router-link>

        <nav class="site-header__nav">
          <router-link
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            :class="{ 'is-active': isActive(item.to) }"
          >
            {{ item.label }}
          </router-link>
        </nav>

        <div class="site-header__actions">
          <template v-if="currentUser">
            <router-link class="site-header__entry" to="/dashboard/profile">我的主页</router-link>
            <el-dropdown>
              <div class="site-header__user">
                <el-avatar :size="34" :src="currentUser.avatar">
                  {{ currentUser.userName?.slice(0, 1) }}
                </el-avatar>
                <div>
                  <strong>{{ currentUser.userName || currentUser.userAccount }}</strong>
                  <span>{{ currentRoleLabel }}</span>
                </div>
              </div>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="router.push('/dashboard/profile')">个人主页</el-dropdown-item>
                  <el-dropdown-item @click="router.push('/dashboard/favorites')">我的收藏</el-dropdown-item>
                  <el-dropdown-item @click="router.push('/dashboard/orders')">我的订单</el-dropdown-item>
                  <el-dropdown-item v-if="canVisitManager" @click="router.push('/dashboard/merchant')">商家后台</el-dropdown-item>
                  <el-dropdown-item v-if="canVisitAdmin" @click="router.push('/dashboard/admin')">平台后台</el-dropdown-item>
                  <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <router-link to="/login">
              <el-button text>登录</el-button>
            </router-link>
            <router-link to="/register">
              <el-button type="primary" round>注册</el-button>
            </router-link>
          </template>
        </div>
      </div>
    </header>

    <main class="public-layout__main">
      <router-view />
    </main>

    <footer class="public-layout__footer">
      <div class="container public-layout__footer-inner">
        <div>
          <strong>去哪评</strong>
          <p>找店、看评价、领优惠、再决定去不去。</p>
        </div>
        <span>做选择之前，先把真实评价和优惠信息看清楚。</span>
      </div>
    </footer>
  </div>
</template>

<style scoped lang="scss">
.public-layout {
  min-height: 100vh;
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 50;
  background: rgba(255, 255, 255, 0.96);
  border-bottom: 1px solid rgba(229, 199, 132, 0.3);
  backdrop-filter: blur(12px);
}

.site-header__inner {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 28px;
  min-height: 68px;
}

.site-header__brand {
  text-decoration: none;
}

.site-header__nav {
  display: flex;
  align-items: center;
  gap: 28px;
}

.site-header__nav a {
  position: relative;
  padding: 6px 0;
  color: #5f5650;
  text-decoration: none;
  font-weight: 600;
}

.site-header__nav a.is-active,
.site-header__nav a:hover {
  color: #111016;
}

.site-header__nav a.is-active::after,
.site-header__nav a:hover::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: -18px;
  left: 0;
  height: 3px;
  border-radius: 999px;
  background: linear-gradient(90deg, #ffb400, #ff7a00);
}

.site-header__actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.site-header__entry {
  padding: 10px 16px;
  border-radius: 999px;
  background: #fff7e8;
  color: #8b5a00;
  text-decoration: none;
  font-weight: 600;
}

.site-header__user {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 10px;
  border-radius: 999px;
  border: 1px solid rgba(229, 199, 132, 0.26);
  background: #fff;
  cursor: pointer;
}

.site-header__user strong {
  display: block;
  color: var(--color-title);
  font-size: 14px;
}

.site-header__user span {
  display: block;
  margin-top: 2px;
  color: var(--color-muted);
  font-size: 12px;
}

.public-layout__main {
  padding-bottom: 48px;
}

.public-layout__footer {
  padding: 24px 0 34px;
  border-top: 1px solid rgba(229, 199, 132, 0.2);
  background: rgba(255, 252, 246, 0.8);
}

.public-layout__footer-inner {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  color: #7b6c5f;
  font-size: 13px;
}

.public-layout__footer-inner strong {
  color: var(--color-title);
}

.public-layout__footer-inner p {
  margin: 6px 0 0;
}

@media (max-width: 960px) {
  .site-header__inner {
    grid-template-columns: 1fr;
    padding: 12px 0;
  }

  .site-header__nav {
    gap: 18px;
    flex-wrap: wrap;
  }

  .site-header__actions,
  .public-layout__footer-inner {
    flex-wrap: wrap;
  }

  .site-header__nav a.is-active::after,
  .site-header__nav a:hover::after {
    bottom: -8px;
  }
}
</style>
