import { createRouter, createWebHistory } from 'vue-router';
import { pinia } from '@/stores';
import { useAuthStore } from '@/stores/auth';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: () => import('@/layouts/H5Layout.vue'),
      children: [
        {
          path: '',
          name: 'home',
          component: () => import('@/pages/HomePage.vue'),
          meta: { title: '首页' },
        },
        {
          path: 'discover',
          name: 'discover',
          component: () => import('@/pages/DiscoverPage.vue'),
          meta: { title: '发现店铺' },
        },
        {
          path: 'shops/:id',
          name: 'shop-detail',
          component: () => import('@/pages/ShopDetailPage.vue'),
          meta: { title: '店铺详情', hideTabBar: true },
        },
        {
          path: 'me',
          name: 'me',
          component: () => import('@/pages/MePage.vue'),
          meta: { title: '我的' },
        },
      ],
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/pages/LoginPage.vue'),
      meta: { title: '登录', guestOnly: true },
    },
  ],
  scrollBehavior() {
    return { top: 0 };
  },
});

router.beforeEach(async (to) => {
  const authStore = useAuthStore(pinia);

  if (!authStore.initialized) {
    await authStore.loadCurrentUser();
  }

  if (to.meta.title) {
    document.title = `${String(to.meta.title)} | 去哪评 H5`;
  }

  if (to.meta.guestOnly && authStore.isLoggedIn) {
    return { name: 'me' };
  }

  return true;
});

export default router;
