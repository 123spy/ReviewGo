import { computed, reactive } from 'vue';
import { ElMessage } from 'element-plus';
import { adminApi } from '@/api/services';
import type { CategoryVO, CommentVO, CouponOrderVO, CouponVO, ShopRatingVO, ShopVO, UserCouponVO, UserVO } from '@/types/models';

export function useAdminConsole() {
  const usersState = reactive({
    loading: false,
    list: [] as UserVO[],
    total: 0,
    query: { current: 1, pageSize: 10, searchText: '' },
  });

  const shopsState = reactive({
    loading: false,
    list: [] as ShopVO[],
    total: 0,
    query: { current: 1, pageSize: 10, searchText: '' },
  });

  const couponsState = reactive({
    loading: false,
    list: [] as CouponVO[],
    total: 0,
    query: { current: 1, pageSize: 10, searchText: '' },
  });

  const ordersState = reactive({
    loading: false,
    list: [] as CouponOrderVO[],
    total: 0,
    query: { current: 1, pageSize: 10, searchText: '' },
  });

  const opsState = reactive({
    loading: false,
    categories: [] as CategoryVO[],
    comments: [] as CommentVO[],
    ratings: [] as ShopRatingVO[],
    userCoupons: [] as UserCouponVO[],
  });

  const summaryCards = computed(() => [
    { label: '用户总数', value: usersState.total },
    { label: '店铺总数', value: shopsState.total },
    { label: '券活动', value: couponsState.total },
    { label: '待支付订单', value: ordersState.list.filter((item) => item.status === 0).length },
  ]);

  async function loadUsers() {
    usersState.loading = true;
    try {
      const result = await adminApi.listUsers({ ...usersState.query, sortField: 'id', sortOrder: 'descend' });
      usersState.list = result.records;
      usersState.total = result.total;
    } finally {
      usersState.loading = false;
    }
  }

  async function loadShops() {
    shopsState.loading = true;
    try {
      const result = await adminApi.listShops({ ...shopsState.query, sortField: 'id', sortOrder: 'descend' });
      shopsState.list = result.records;
      shopsState.total = result.total;
    } finally {
      shopsState.loading = false;
    }
  }

  async function loadCoupons() {
    couponsState.loading = true;
    try {
      const result = await adminApi.listCoupons({ ...couponsState.query, sortField: 'id', sortOrder: 'descend' });
      couponsState.list = result.records;
      couponsState.total = result.total;
    } finally {
      couponsState.loading = false;
    }
  }

  async function loadOrders() {
    ordersState.loading = true;
    try {
      const result = await adminApi.listOrders({ ...ordersState.query, sortField: 'id', sortOrder: 'descend' });
      ordersState.list = result.records;
      ordersState.total = result.total;
    } finally {
      ordersState.loading = false;
    }
  }

  async function loadOps() {
    opsState.loading = true;
    try {
      const [categories, comments, ratings, userCoupons] = await Promise.all([
        adminApi.listCategories({ current: 1, pageSize: 8, sortField: 'sort', sortOrder: 'ascend' }),
        adminApi.listComments({ current: 1, pageSize: 8, sortField: 'id', sortOrder: 'descend' }),
        adminApi.listRatings({ current: 1, pageSize: 8, sortField: 'id', sortOrder: 'descend' }),
        adminApi.listUserCoupons({ current: 1, pageSize: 8, sortField: 'id', sortOrder: 'descend' }),
      ]);
      opsState.categories = categories.records;
      opsState.comments = comments.records;
      opsState.ratings = ratings.records;
      opsState.userCoupons = userCoupons.records;
    } finally {
      opsState.loading = false;
    }
  }

  async function removeUser(id: number) {
    await adminApi.deleteUser(id);
    ElMessage.success('用户已删除');
    await loadUsers();
  }

  async function removeShop(id: number) {
    await adminApi.deleteShop(id);
    ElMessage.success('店铺已删除');
    await loadShops();
  }

  async function removeCoupon(id: number) {
    await adminApi.deleteCoupon(id);
    ElMessage.success('优惠券已删除');
    await loadCoupons();
  }

  async function removeOrder(id: number) {
    await adminApi.deleteOrder(id);
    ElMessage.success('订单已删除');
    await loadOrders();
  }

  async function removeCategory(id: number) {
    await adminApi.deleteCategory(id);
    ElMessage.success('分类已删除');
    await loadOps();
  }

  async function removeComment(id: number) {
    await adminApi.deleteComment(id);
    ElMessage.success('评论已删除');
    await loadOps();
  }

  async function removeRating(id: number) {
    await adminApi.deleteRating(id);
    ElMessage.success('评分已删除');
    await loadOps();
  }

  async function removeUserCoupon(id: number) {
    await adminApi.deleteUserCoupon(id);
    ElMessage.success('用户券已删除');
    await loadOps();
  }

  async function refreshAll() {
    await Promise.all([loadUsers(), loadShops(), loadCoupons(), loadOrders(), loadOps()]);
  }

  return {
    usersState,
    shopsState,
    couponsState,
    ordersState,
    opsState,
    summaryCards,
    loadUsers,
    loadShops,
    loadCoupons,
    loadOrders,
    loadOps,
    refreshAll,
    removeUser,
    removeShop,
    removeCoupon,
    removeOrder,
    removeCategory,
    removeComment,
    removeRating,
    removeUserCoupon,
  };
}
