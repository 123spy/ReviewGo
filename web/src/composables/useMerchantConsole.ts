import { computed, ref } from 'vue';
import { ElMessage } from 'element-plus';
import { adminApi, shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CommentVO, CouponVO, ShopMediaVO, ShopRatingVO, ShopVO } from '@/types/models';
import { formatNumber } from '@/utils/format';

export function useMerchantConsole() {
  const authStore = useAuthStore();

  const shopsLoading = ref(false);
  const detailLoading = ref(false);
  const uploadLoading = ref(false);

  const shops = ref<ShopVO[]>([]);
  const selectedShopId = ref<number>();
  const coupons = ref<CouponVO[]>([]);
  const comments = ref<CommentVO[]>([]);
  const ratings = ref<ShopRatingVO[]>([]);
  const mediaList = ref<ShopMediaVO[]>([]);

  const isAdminView = computed(() => authStore.currentUser?.userRole === 'admin');
  const selectedShop = computed(() => shops.value.find((item) => item.id === selectedShopId.value));
  const imageMedia = computed(() => mediaList.value.filter((item) => item.type === 1));
  const videoMedia = computed(() => mediaList.value.filter((item) => item.type === 2));
  const activeCouponCount = computed(() => coupons.value.filter((item) => item.status === 1).length);
  const latestComments = computed(() => comments.value.slice(0, 6));
  const latestRatings = computed(() => ratings.value.slice(0, 8));
  const averageScore = computed(() => {
    if (!ratings.value.length) {
      return Number(selectedShop.value?.avgScore || 0).toFixed(1);
    }

    const total = ratings.value.reduce((sum, item) => sum + Number(item.score || 0), 0);
    return (total / ratings.value.length).toFixed(1);
  });
  const summaryCards = computed(() => [
    { label: '管理门店', value: formatNumber(shops.value.length), note: '你当前账号可以查看和维护的店铺数量。' },
    { label: '活动与券', value: formatNumber(activeCouponCount.value), note: '当前门店仍在展示或售卖中的优惠活动。' },
    { label: '顾客评论', value: formatNumber(comments.value.length), note: '最近拉取到的店铺评论数量。' },
    { label: '图片素材', value: formatNumber(imageMedia.value.length), note: '门店正在使用中的图片素材数量。' },
  ]);

  async function loadManagedShops() {
    shopsLoading.value = true;
    try {
      const result = await shopApi.listShops({
        current: 1,
        pageSize: 50,
        ...(isAdminView.value ? {} : { managerId: authStore.currentUser?.id }),
        sortField: 'id',
        sortOrder: 'descend',
      });
      shops.value = result.records;

      if (!shops.value.length) {
        selectedShopId.value = undefined;
        coupons.value = [];
        comments.value = [];
        ratings.value = [];
        mediaList.value = [];
        return;
      }

      const nextShopId = shops.value.some((item) => item.id === selectedShopId.value)
        ? selectedShopId.value
        : shops.value[0].id;
      await selectShop(nextShopId!);
    } finally {
      shopsLoading.value = false;
    }
  }

  async function loadShopDetailData() {
    if (!selectedShopId.value) {
      coupons.value = [];
      comments.value = [];
      ratings.value = [];
      mediaList.value = [];
      return;
    }

    detailLoading.value = true;
    try {
      const [couponPage, commentPage, ratingPage, media] = await Promise.all([
        shopApi.listCoupons({
          current: 1,
          pageSize: 30,
          shopId: selectedShopId.value,
          sortField: 'id',
          sortOrder: 'descend',
        }),
        shopApi.listComments({
          current: 1,
          pageSize: 20,
          shopId: selectedShopId.value,
          sortField: 'id',
          sortOrder: 'descend',
        }),
        shopApi.listRatings({
          current: 1,
          pageSize: 20,
          shopId: selectedShopId.value,
          sortField: 'id',
          sortOrder: 'descend',
        }),
        shopApi.listShopMedia(selectedShopId.value),
      ]);

      coupons.value = couponPage.records;
      comments.value = commentPage.records;
      ratings.value = ratingPage.records;
      mediaList.value = media;
    } finally {
      detailLoading.value = false;
    }
  }

  async function selectShop(shopId: number) {
    selectedShopId.value = shopId;
    await loadShopDetailData();
  }

  async function refreshAll() {
    await loadManagedShops();
  }

  async function handleDeleteMedia(id: number) {
    await adminApi.deleteShopMedia(id);
    ElMessage.success('素材已删除');
    await loadShopDetailData();
  }

  async function uploadMedia(type: 'image' | 'video', files: File[]) {
    if (!selectedShopId.value || !files.length) {
      return;
    }

    uploadLoading.value = true;
    try {
      if (type === 'image') {
        await adminApi.uploadShopImages(selectedShopId.value, files);
      } else {
        await adminApi.uploadShopVideos(selectedShopId.value, files);
      }
      ElMessage.success(type === 'image' ? '图片已上传' : '视频已上传');
      await loadShopDetailData();
    } finally {
      uploadLoading.value = false;
    }
  }

  return {
    authStore,
    shopsLoading,
    detailLoading,
    uploadLoading,
    shops,
    selectedShopId,
    selectedShop,
    coupons,
    comments,
    ratings,
    mediaList,
    imageMedia,
    videoMedia,
    activeCouponCount,
    latestComments,
    latestRatings,
    averageScore,
    summaryCards,
    loadManagedShops,
    loadShopDetailData,
    selectShop,
    refreshAll,
    handleDeleteMedia,
    uploadMedia,
  };
}
