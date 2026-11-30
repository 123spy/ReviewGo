import { createRouter, createWebHistory } from 'vue-router';
import { pinia } from '@/stores';
import { useAuthStore } from '@/stores/auth';

function getDefaultDashboardRoute(role?: string) {
  if (role === 'admin') {
    return { name: 'dashboard-admin-home' };
  }
  if (role === 'manager') {
    return { name: 'dashboard-merchant-home' };
  }
  return { name: 'dashboard-profile' };
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/wx',
      component: () => import('@/wx/layouts/WxLayout.vue'),
      children: [
        {
          path: '',
          name: 'wx-home',
          component: () => import('@/wx/pages/WxHomePage.vue'),
          meta: { title: '移动首页' },
        },
        {
          path: 'discover',
          name: 'wx-discover',
          component: () => import('@/wx/pages/WxDiscoverPage.vue'),
          meta: { title: '发现店铺' },
        },
        {
          path: 'shops/:id',
          name: 'wx-shop-detail',
          component: () => import('@/wx/pages/WxShopDetailPage.vue'),
          meta: { title: '店铺详情', hideWxTab: true },
        },
        {
          path: 'me',
          name: 'wx-me',
          component: () => import('@/wx/pages/WxMePage.vue'),
          meta: { title: '我的' },
        },
      ],
    },
    {
      path: '/wx/login',
      name: 'wx-login',
      component: () => import('@/wx/pages/WxLoginPage.vue'),
      meta: { title: '移动登录', guestOnly: true },
    },
    {
      path: '/',
      component: () => import('@/layouts/PublicLayout.vue'),
      children: [
        {
          path: '',
          name: 'home',
          component: () => import('@/pages/public/HomePage.vue'),
          meta: { title: '首页' },
        },
        {
          path: 'shops',
          name: 'shops',
          component: () => import('@/pages/public/ShopsPage.vue'),
          meta: { title: '发现店铺' },
        },
        {
          path: 'shops/:id',
          name: 'shop-detail',
          component: () => import('@/pages/public/ShopDetailPage.vue'),
          meta: { title: '店铺详情' },
        },
      ],
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/pages/auth/LoginPage.vue'),
      meta: { title: '登录', guestOnly: true },
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/pages/auth/RegisterPage.vue'),
      meta: { title: '注册', guestOnly: true },
    },
    {
      path: '/dashboard',
      component: () => import('@/layouts/DashboardLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'dashboard-home',
          redirect: () => {
            const authStore = useAuthStore(pinia);
            return getDefaultDashboardRoute(authStore.currentUser?.userRole);
          },
        },
        {
          path: 'profile',
          name: 'dashboard-profile',
          component: () => import('@/pages/user/WorkspacePage.vue'),
          meta: { title: '个人主页', requiresAuth: true },
        },
        {
          path: 'favorites',
          name: 'dashboard-favorites',
          component: () => import('@/pages/user/FavoritesPage.vue'),
          meta: { title: '我的收藏', requiresAuth: true },
        },
        {
          path: 'coupons',
          name: 'dashboard-coupons',
          component: () => import('@/pages/user/CouponsPage.vue'),
          meta: { title: '我的券包', requiresAuth: true },
        },
        {
          path: 'orders',
          name: 'dashboard-orders',
          component: () => import('@/pages/user/OrdersPage.vue'),
          meta: { title: '我的订单', requiresAuth: true },
        },
        {
          path: 'settings',
          name: 'dashboard-settings',
          component: () => import('@/pages/user/ProfileSettingsPage.vue'),
          meta: { title: '资料设置', requiresAuth: true },
        },
        {
          path: 'merchant',
          name: 'dashboard-merchant-home',
          component: () => import('@/pages/manager/ManagerConsolePage.vue'),
          meta: { title: '商家首页', requiresAuth: true, roles: ['manager', 'admin'] },
        },
        {
          path: 'merchant/shops',
          name: 'dashboard-merchant-shops',
          component: () => import('@/pages/manager/MerchantShopsPage.vue'),
          meta: { title: '门店总览', requiresAuth: true, roles: ['manager', 'admin'] },
        },
        {
          path: 'merchant/campaigns',
          name: 'dashboard-merchant-campaigns',
          component: () => import('@/pages/manager/MerchantCampaignsPage.vue'),
          meta: { title: '活动与券', requiresAuth: true, roles: ['manager', 'admin'] },
        },
        {
          path: 'merchant/feedback',
          name: 'dashboard-merchant-feedback',
          component: () => import('@/pages/manager/MerchantFeedbackPage.vue'),
          meta: { title: '评价反馈', requiresAuth: true, roles: ['manager', 'admin'] },
        },
        {
          path: 'merchant/media',
          name: 'dashboard-merchant-media',
          component: () => import('@/pages/manager/MerchantMediaPage.vue'),
          meta: { title: '素材中心', requiresAuth: true, roles: ['manager', 'admin'] },
        },
        {
          path: 'overview',
          name: 'dashboard-overview',
          component: () => import('@/pages/admin/OverviewPage.vue'),
          meta: { title: '经营总览', requiresAuth: true, roles: ['manager', 'admin'] },
        },
        {
          path: 'admin',
          name: 'dashboard-admin-home',
          component: () => import('@/pages/admin/AdminConsolePage.vue'),
          meta: { title: '平台首页', requiresAuth: true, roles: ['admin'] },
        },
        {
          path: 'admin/users',
          name: 'dashboard-admin-users',
          component: () => import('@/pages/admin/AdminUsersPage.vue'),
          meta: { title: '用户管理', requiresAuth: true, roles: ['admin'] },
        },
        {
          path: 'admin/shops',
          name: 'dashboard-admin-shops',
          component: () => import('@/pages/admin/AdminShopsPage.vue'),
          meta: { title: '店铺管理', requiresAuth: true, roles: ['admin'] },
        },
        {
          path: 'admin/coupons',
          name: 'dashboard-admin-coupons',
          component: () => import('@/pages/admin/AdminCouponsPage.vue'),
          meta: { title: '券活动', requiresAuth: true, roles: ['admin'] },
        },
        {
          path: 'admin/orders',
          name: 'dashboard-admin-orders',
          component: () => import('@/pages/admin/AdminOrdersPage.vue'),
          meta: { title: '订单管理', requiresAuth: true, roles: ['admin'] },
        },
        {
          path: 'admin/ops',
          name: 'dashboard-admin-ops',
          component: () => import('@/pages/admin/AdminOpsPage.vue'),
          meta: { title: '运营数据', requiresAuth: true, roles: ['admin'] },
        },
        {
          path: 'admin/monitor',
          name: 'dashboard-admin-monitor',
          component: () => import('@/pages/admin/AdminMonitorPage.vue'),
          meta: { title: '链路监控', requiresAuth: true, roles: ['admin'] },
        },
      ],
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
    document.title = `${to.meta.title} | 去哪评`;
  }

  if (to.meta.requiresAuth && !authStore.isLoggedIn) {
    return {
      name: 'login',
      query: { redirect: to.fullPath },
    };
  }

  if (to.meta.guestOnly && authStore.isLoggedIn) {
    return getDefaultDashboardRoute(authStore.currentUser?.userRole);
  }

  if (to.meta.roles?.length) {
    const role = authStore.currentUser?.userRole;
    if (!role || !to.meta.roles.includes(role)) {
      return getDefaultDashboardRoute(authStore.currentUser?.userRole);
    }
  }

  return true;
});

export default router;
