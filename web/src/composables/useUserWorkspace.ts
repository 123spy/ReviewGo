import { computed, reactive, ref, watch } from 'vue';
import { ElMessage } from 'element-plus';
import type { UploadProps } from 'element-plus';
import { authApi, orderApi, shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CouponOrderVO, FavoriteVO, UserCouponVO } from '@/types/models';
import { formatCurrency, formatNumber } from '@/utils/format';

function getTimeValue(value?: string) {
  const time = value ? new Date(value).getTime() : Number.MAX_SAFE_INTEGER;
  return Number.isNaN(time) ? Number.MAX_SAFE_INTEGER : time;
}

export function useUserWorkspace() {
  const authStore = useAuthStore();

  const favoritesLoading = ref(false);
  const couponsLoading = ref(false);
  const ordersLoading = ref(false);
  const profileSaving = ref(false);

  const favorites = ref<FavoriteVO[]>([]);
  const userCoupons = ref<UserCouponVO[]>([]);
  const orders = ref<CouponOrderVO[]>([]);

  const payDialogVisible = ref(false);
  const selectedOrder = ref<CouponOrderVO | null>(null);
  const payType = ref('wechat');

  const profileForm = reactive({
    userName: '',
    userPhone: '',
    avatar: '',
    userProfile: '',
  });

  const currentUserId = computed(() => authStore.currentUser?.id || 0);
  const availableCouponCount = computed(() => userCoupons.value.filter((item) => item.status === 0).length);
  const pendingOrderCount = computed(() => orders.value.filter((item) => item.status === 0).length);
  const totalSpend = computed(() =>
    orders.value
      .filter((item) => item.status === 1 || item.status === 3)
      .reduce((sum, item) => sum + Number(item.payAmount || item.totalAmount || 0), 0),
  );
  const favoriteSpotlight = computed(() => favorites.value[0] || null);
  const featuredFavorites = computed(() => favorites.value.slice(0, 4));
  const recentOrders = computed(() => orders.value.slice(0, 4));
  const expiringCoupons = computed(() =>
    [...userCoupons.value]
      .sort((a, b) => getTimeValue(a.expireTime) - getTimeValue(b.expireTime))
      .slice(0, 4),
  );
  const summaryCards = computed(() => [
    { label: '收藏店铺', value: formatNumber(favorites.value.length), note: '把值得回头的好店固定在自己的清单里。' },
    { label: '可用优惠券', value: formatNumber(availableCouponCount.value), note: '挑到想去的店时，直接从券包里下单。' },
    { label: '待支付订单', value: formatNumber(pendingOrderCount.value), note: '还差一步就能把想买的优惠券锁定下来。' },
    { label: '累计消费', value: formatCurrency(totalSpend.value), note: '你的消费记录会沉淀成更清晰的偏好画像。' },
  ]);

  watch(
    () => authStore.currentUser,
    (user) => {
      profileForm.userName = user?.userName || '';
      profileForm.userPhone = user?.userPhone || '';
      profileForm.avatar = user?.avatar || '';
      profileForm.userProfile = user?.userProfile || '';
    },
    { immediate: true },
  );

  async function loadFavorites() {
    if (!currentUserId.value) {
      favorites.value = [];
      return;
    }

    favoritesLoading.value = true;
    try {
      const result = await shopApi.listFavorites({
        current: 1,
        pageSize: 60,
        userId: currentUserId.value,
        sortField: 'id',
        sortOrder: 'descend',
      });
      favorites.value = result.records;
    } finally {
      favoritesLoading.value = false;
    }
  }

  async function loadUserCoupons() {
    couponsLoading.value = true;
    try {
      const result = await orderApi.listUserCoupons({
        current: 1,
        pageSize: 60,
        sortField: 'id',
        sortOrder: 'descend',
      });
      userCoupons.value = result.records;
    } finally {
      couponsLoading.value = false;
    }
  }

  async function loadOrders() {
    ordersLoading.value = true;
    try {
      const result = await orderApi.listOrders({
        current: 1,
        pageSize: 60,
        sortField: 'id',
        sortOrder: 'descend',
      });
      orders.value = result.records;
    } finally {
      ordersLoading.value = false;
    }
  }

  async function loadAll() {
    await Promise.all([loadFavorites(), loadUserCoupons(), loadOrders()]);
  }

  async function handleRemoveFavorite(row: FavoriteVO) {
    await shopApi.revokeFavorite(row.id);
    ElMessage.success('已取消收藏');
    await loadFavorites();
  }

  function openPayDialog(order: CouponOrderVO) {
    selectedOrder.value = order;
    payType.value = 'wechat';
    payDialogVisible.value = true;
  }

  async function handlePay() {
    if (!selectedOrder.value) {
      return;
    }

    await orderApi.payOrder({
      id: selectedOrder.value.id,
      type: payType.value,
    });
    ElMessage.success('支付成功');
    payDialogVisible.value = false;
    await Promise.all([loadOrders(), loadUserCoupons()]);
  }

  async function handleCancelOrder(order: CouponOrderVO) {
    await orderApi.cancelOrder({
      id: order.id,
      userCouponId: order.userCouponId,
    });
    ElMessage.success('订单已取消');
    await Promise.all([loadOrders(), loadUserCoupons()]);
  }

  async function handleSaveProfile() {
    profileSaving.value = true;
    try {
      await authStore.updateProfile(profileForm);
      ElMessage.success('资料已更新');
    } finally {
      profileSaving.value = false;
    }
  }

  const handleAvatarChange: UploadProps['onChange'] = async (uploadFile) => {
    if (!uploadFile.raw) {
      return;
    }

    profileSaving.value = true;
    try {
      const url = await authApi.uploadAvatar(uploadFile.raw);
      profileForm.avatar = url;
      await authStore.updateProfile({ avatar: url });
      ElMessage.success('头像已更新');
    } finally {
      profileSaving.value = false;
    }
  };

  return {
    authStore,
    favoritesLoading,
    couponsLoading,
    ordersLoading,
    profileSaving,
    favorites,
    userCoupons,
    orders,
    payDialogVisible,
    selectedOrder,
    payType,
    profileForm,
    availableCouponCount,
    pendingOrderCount,
    totalSpend,
    favoriteSpotlight,
    featuredFavorites,
    recentOrders,
    expiringCoupons,
    summaryCards,
    loadFavorites,
    loadUserCoupons,
    loadOrders,
    loadAll,
    handleRemoveFavorite,
    openPayDialog,
    handlePay,
    handleCancelOrder,
    handleSaveProfile,
    handleAvatarChange,
  };
}
