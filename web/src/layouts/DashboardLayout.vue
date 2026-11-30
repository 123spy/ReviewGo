<script setup lang="ts">
import { computed } from 'vue';
import { ElMessageBox } from 'element-plus';
import { useRoute, useRouter } from 'vue-router';
import AppLogo from '@/components/common/AppLogo.vue';
import { useAuthStore } from '@/stores/auth';
import { ADMIN_CENTER_LINKS, MERCHANT_CENTER_LINKS, ROLE_OPTIONS, USER_CENTER_LINKS } from '@/utils/constants';
import { resolveOption } from '@/utils/format';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();

const currentUser = computed(() => authStore.currentUser);
const currentRoleLabel = computed(() => resolveOption(ROLE_OPTIONS, currentUser.value?.userRole).label);

const topNavItems = computed(() => {
  const items = [
    { label: '首页', to: '/' },
    { label: '发现店铺', to: '/shops' },
    { label: '个人主页', to: '/dashboard/profile' },
  ];

  if (['manager', 'admin'].includes(currentUser.value?.userRole || '')) {
    items.push({ label: '经营总览', to: '/dashboard/overview' });
  }

  if (currentUser.value?.userRole === 'admin') {
    items.push({ label: '平台首页', to: '/dashboard/admin' });
  }

  return items;
});

const dashboardGroups = computed(() => {
  const role = currentUser.value?.userRole || 'user';
  const groups = [
    { label: '我的空间', items: USER_CENTER_LINKS.filter((item) => item.roles.includes(role)) },
    { label: '商家工作台', items: MERCHANT_CENTER_LINKS.filter((item) => item.roles.includes(role)) },
    { label: '平台管理', items: ADMIN_CENTER_LINKS.filter((item) => item.roles.includes(role)) },
  ];

  return groups.filter((group) => group.items.length);
});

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
  <div class="dashboard-layout">
    <header class="site-header">
      <div class="container site-header__inner">
        <router-link class="site-header__brand" to="/">
          <AppLogo />
        </router-link>

        <nav class="site-header__nav">
          <router-link
            v-for="item in topNavItems"
            :key="item.to"
            :to="item.to"
            :class="{ 'is-active': isActive(item.to) }"
          >
            {{ item.label }}
          </router-link>
        </nav>

        <div class="site-header__actions">
          <el-dropdown>
            <div class="site-header__user">
              <el-avatar :size="36" :src="currentUser?.avatar">
                {{ currentUser?.userName?.slice(0, 1) }}
              </el-avatar>
              <div>
                <strong>{{ currentUser?.userName || currentUser?.userAccount }}</strong>
                <span>{{ currentRoleLabel }}</span>
              </div>
            </div>
              <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item @click="router.push('/dashboard/profile')">个人主页</el-dropdown-item>
                <el-dropdown-item
                  v-for="item in dashboardGroups.flatMap((group) => group.items).filter((item) => item.path !== '/dashboard/profile')"
                  :key="item.path"
                  @click="router.push(item.path)"
                >
                  {{ item.label }}
                </el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>

    <section class="dashboard-subnav">
      <div class="container dashboard-subnav__inner">
        <div v-for="group in dashboardGroups" :key="group.label" class="dashboard-subnav__group">
          <span class="dashboard-subnav__label">{{ group.label }}</span>
          <div class="dashboard-subnav__chips">
            <router-link
              v-for="item in group.items"
              :key="item.path"
              :to="item.path"
              :class="{ 'is-active': isActive(item.path) }"
            >
              {{ item.label }}
            </router-link>
          </div>
        </div>
      </div>
    </section>

    <main class="dashboard-layout__main">
      <div class="container">
        <router-view />
      </div>
    </main>
  </div>
</template>

<style scoped lang="scss">
.dashboard-layout {
  min-height: 100vh;
  background:
    radial-gradient(circle at top left, rgba(46, 144, 255, 0.12), transparent 24%),
    radial-gradient(circle at bottom right, rgba(255, 138, 72, 0.12), transparent 24%),
    linear-gradient(180deg, #f6f8fc 0%, #f4efe9 100%);
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 40;
  border-bottom: 1px solid rgba(193, 181, 176, 0.22);
  background: rgba(255, 255, 255, 0.84);
  backdrop-filter: blur(18px);
}

.site-header__inner {
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 28px;
  min-height: 72px;
}

.site-header__brand {
  text-decoration: none;
}

.site-header__nav {
  display: inline-flex;
  align-items: center;
  gap: 26px;
  flex-wrap: wrap;
}

.site-header__nav a {
  position: relative;
  padding: 8px 0;
  color: #5f5963;
  text-decoration: none;
  font-weight: 600;
  transition: color 0.22s ease;
}

.site-header__nav a::after {
  content: '';
  position: absolute;
  right: 0;
  bottom: -14px;
  left: 0;
  height: 3px;
  border-radius: 999px;
  background: linear-gradient(90deg, #2e90ff, #ff8a48);
  transform: scaleX(0);
  transform-origin: center;
  transition: transform 0.22s ease;
}

.site-header__nav a:hover,
.site-header__nav a.is-active {
  color: var(--color-title);
}

.site-header__nav a:hover::after,
.site-header__nav a.is-active::after {
  transform: scaleX(1);
}

.site-header__actions {
  display: flex;
  align-items: center;
}

.site-header__user {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 6px 10px;
  border-radius: 999px;
  cursor: pointer;
  background: rgba(247, 248, 251, 0.92);
  border: 1px solid rgba(193, 181, 176, 0.2);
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

.dashboard-subnav {
  position: sticky;
  top: 72px;
  z-index: 30;
  border-bottom: 1px solid rgba(193, 181, 176, 0.18);
  background: rgba(255, 255, 255, 0.66);
  backdrop-filter: blur(16px);
}

.dashboard-subnav__inner {
  display: grid;
  gap: 14px;
  padding: 14px 0;
}

.dashboard-subnav__group {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
}

.dashboard-subnav__label {
  flex: 0 0 auto;
  color: var(--color-muted);
  font-size: 12px;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.dashboard-subnav__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  min-width: 0;
}

.dashboard-subnav__chips a {
  padding: 10px 16px;
  border-radius: 999px;
  text-decoration: none;
  color: var(--color-body);
  font-weight: 600;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(193, 181, 176, 0.22);
  transition:
    transform 0.2s ease,
    border-color 0.2s ease,
    color 0.2s ease,
    box-shadow 0.2s ease;
}

.dashboard-subnav__chips a:hover,
.dashboard-subnav__chips a.is-active {
  color: var(--color-title);
  border-color: rgba(217, 101, 51, 0.34);
  box-shadow: 0 14px 28px rgba(29, 24, 21, 0.08);
  transform: translateY(-1px);
}

.dashboard-layout__main {
  padding: 28px 0 56px;
}

@media (max-width: 1080px) {
  .site-header__inner {
    grid-template-columns: 1fr;
    padding: 14px 0;
  }

  .site-header__nav {
    gap: 18px;
  }

  .site-header__nav a::after {
    bottom: -6px;
  }

  .site-header__actions {
    justify-content: flex-start;
  }

  .dashboard-subnav {
    top: 126px;
  }

  .dashboard-subnav__group {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
