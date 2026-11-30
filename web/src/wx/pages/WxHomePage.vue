<script setup lang="ts">
import { Location, Search, Tickets } from '@element-plus/icons-vue';
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { commonApi, shopApi } from '@/api/services';
import type { CategoryVO, CouponVO, ShopVO } from '@/types/models';
import { formatCurrency, formatNumber, getCoverImage } from '@/utils/format';
import WxSectionHeader from '@/wx/components/WxSectionHeader.vue';
import WxShopCard from '@/wx/components/WxShopCard.vue';

const router = useRouter();

const loading = ref(false);
const locating = ref(false);
const categories = ref<CategoryVO[]>([]);
const hotShops = ref<ShopVO[]>([]);
const nearbyShops = ref<ShopVO[]>([]);
const featuredCoupons = ref<CouponVO[]>([]);
const locationLabel = ref('点击获取附近店铺');

const searchForm = reactive({
  keyword: '',
});

const bannerShop = computed(() => hotShops.value[0]);
const quickCategories = computed(() => categories.value.slice(0, 8));
const showcaseShops = computed(() => hotShops.value.slice(0, 4));

async function loadPage() {
  loading.value = true;
  try {
    const [categoryList, hotShopList, couponPage] = await Promise.all([
      commonApi.getCategories(),
      shopApi.getHotShops(),
      shopApi.listCoupons({
        current: 1,
        pageSize: 4,
        status: 1,
        sortField: 'id',
        sortOrder: 'descend',
      }),
    ]);

    categories.value = categoryList;
    hotShops.value = hotShopList;
    featuredCoupons.value = couponPage.records;
  } finally {
    loading.value = false;
  }
}

function searchShops() {
  router.push({
    name: 'wx-discover',
    query: searchForm.keyword.trim() ? { keyword: searchForm.keyword.trim() } : undefined,
  });
}

function openCategory(categoryId?: number) {
  router.push({
    name: 'wx-discover',
    query: categoryId ? { categoryId: String(categoryId) } : undefined,
  });
}

async function locateNearby() {
  if (!navigator.geolocation) {
    locationLabel.value = '当前浏览器不支持定位';
    return;
  }

  locating.value = true;
  navigator.geolocation.getCurrentPosition(
    async (position) => {
      try {
        const { longitude, latitude } = position.coords;
        locationLabel.value = `定位成功 · ${longitude.toFixed(3)}, ${latitude.toFixed(3)}`;
        nearbyShops.value = await shopApi.getNearShops({
          longitude,
          latitude,
          distance: 5000,
        });
      } catch {
        locationLabel.value = '已获取定位，但附近店铺加载失败';
      } finally {
        locating.value = false;
      }
    },
    () => {
      locating.value = false;
      locationLabel.value = '定位失败，请检查浏览器授权';
    },
    {
      enableHighAccuracy: true,
      timeout: 8000,
      maximumAge: 60000,
    },
  );
}

onMounted(async () => {
  await loadPage();
  locateNearby();
});
</script>

<template>
  <div class="wx-page wx-home-page">
    <section class="wx-home-hero wx-card">
      <div class="wx-home-hero__top">
        <span class="wx-pill">H5 Mobile</span>
        <span class="wx-home-hero__city">{{ bannerShop?.city || '去哪评精选' }}</span>
      </div>
      <h1>手机里打开，也像一个完整的小程序首页。</h1>
      <p>附近高分店、热门商户和可直接下单的优惠券，都压缩在一屏里快速浏览。</p>
      <div class="wx-home-hero__search">
        <label>
          <el-icon><Search /></el-icon>
          <input v-model="searchForm.keyword" type="text" placeholder="搜店名、地址或口味" @keyup.enter="searchShops" />
        </label>
        <button type="button" class="wx-safe-button" @click="searchShops">搜索</button>
      </div>
      <router-link v-if="bannerShop" :to="{ name: 'wx-shop-detail', params: { id: bannerShop.id } }" class="wx-home-hero__banner">
        <img :src="getCoverImage(bannerShop.coverImage || bannerShop.mediaList?.[0]?.url)" :alt="bannerShop.name" />
        <div>
          <strong>{{ bannerShop.name }}</strong>
          <span>{{ bannerShop.address || '点进来看看这家店' }}</span>
        </div>
      </router-link>
    </section>

    <section class="wx-card wx-home-section">
      <WxSectionHeader title="分类速选" caption="保持拇指操作节奏，先选一个方向再往下逛。" />
      <div class="wx-scroll-x wx-home-categories">
        <button type="button" class="wx-home-categories__item is-all" @click="openCategory()">
          全部店铺
        </button>
        <button
          v-for="category in quickCategories"
          :key="category.id"
          type="button"
          class="wx-home-categories__item"
          @click="openCategory(category.id)"
        >
          {{ category.name }}
        </button>
      </div>
    </section>

    <section class="wx-card wx-home-section">
      <WxSectionHeader title="附近推荐" caption="优先展示你身边 5 公里内可到达的店铺。" action-text="重新定位" @action="locateNearby" />
      <div class="wx-home-location wx-soft-card">
        <div>
          <strong>当前位置</strong>
          <p>{{ locationLabel }}</p>
        </div>
        <button type="button" class="wx-home-location__button" :disabled="locating" @click="locateNearby">
          <el-icon><Location /></el-icon>
          {{ locating ? '定位中' : '获取位置' }}
        </button>
      </div>
      <div v-if="nearbyShops.length" class="wx-home-list">
        <WxShopCard v-for="shop in nearbyShops.slice(0, 3)" :key="shop.id" :shop="shop" />
      </div>
      <div v-else class="wx-empty">
        附近店铺还没有加载出来，可能是浏览器未授权定位，或者当前环境不支持地理位置服务。
      </div>
    </section>

    <section class="wx-card wx-home-section">
      <WxSectionHeader title="正在流行" caption="适合第一次打开就先看评分和人气。" action-text="查看全部" @action="router.push({ name: 'wx-discover' })" />
      <div class="wx-home-list">
        <WxShopCard v-for="shop in showcaseShops" :key="shop.id" :shop="shop" />
      </div>
    </section>

    <section class="wx-card wx-home-section">
      <WxSectionHeader title="优惠券" caption="移动端卡片化展示，更像券包而不是传统表格。" />
      <div class="wx-home-coupons">
        <article v-for="coupon in featuredCoupons" :key="coupon.id" class="wx-home-coupon">
          <div>
            <span class="wx-home-coupon__eyebrow">券 {{ coupon.id }}</span>
            <strong>{{ coupon.title || '门店优惠券' }}</strong>
            <p>{{ coupon.description || '适合下单前先收一张，移动端浏览更直观。' }}</p>
          </div>
          <div class="wx-home-coupon__price">
            <el-icon><Tickets /></el-icon>
            <span>{{ formatCurrency(coupon.discountPrice || coupon.price) }}</span>
          </div>
          <small>库存 {{ formatNumber(coupon.stock) }}</small>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.wx-home-page {
  padding-top: 4px;
}

.wx-home-hero,
.wx-home-section {
  padding: 18px;
}

.wx-home-hero {
  background:
    radial-gradient(circle at top right, rgba(53, 120, 255, 0.16), transparent 30%),
    radial-gradient(circle at top left, rgba(255, 132, 67, 0.24), transparent 36%),
    linear-gradient(180deg, #fff5ed 0%, #fff 100%);
}

.wx-home-hero__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.wx-home-hero__city {
  color: var(--wx-text-muted);
  font-size: 13px;
  font-weight: 700;
}

.wx-home-hero h1 {
  margin: 16px 0 0;
  color: var(--wx-text);
  font-size: 30px;
  line-height: 1.12;
  letter-spacing: -0.03em;
}

.wx-home-hero p {
  margin: 12px 0 0;
  color: var(--wx-text-soft);
  font-size: 14px;
  line-height: 1.75;
}

.wx-home-hero__search {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 90px;
  gap: 10px;
  margin-top: 18px;
}

.wx-home-hero__search label {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid rgba(16, 19, 26, 0.06);
}

.wx-home-hero__search input {
  width: 100%;
  height: 48px;
  border: 0;
  outline: none;
  background: transparent;
  font: inherit;
}

.wx-home-hero__banner {
  display: grid;
  grid-template-columns: 96px minmax(0, 1fr);
  gap: 12px;
  margin-top: 18px;
  padding: 10px;
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.82);
  text-decoration: none;
}

.wx-home-hero__banner img {
  width: 96px;
  height: 96px;
  border-radius: 16px;
  object-fit: cover;
}

.wx-home-hero__banner strong {
  display: block;
  margin-top: 10px;
  color: var(--wx-text);
  font-size: 18px;
}

.wx-home-hero__banner span {
  display: block;
  margin-top: 8px;
  color: var(--wx-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.wx-home-categories {
  margin-top: 16px;
}

.wx-home-categories__item {
  padding: 11px 16px;
  border: 0;
  border-radius: 999px;
  background: #f4f7fb;
  color: var(--wx-text-soft);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}

.wx-home-categories__item.is-all {
  background: linear-gradient(135deg, var(--wx-primary), #ff8a49);
  color: #fff;
}

.wx-home-location {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 16px;
  padding: 16px;
}

.wx-home-location strong {
  color: var(--wx-text);
  font-size: 16px;
}

.wx-home-location p {
  margin: 8px 0 0;
  color: var(--wx-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.wx-home-location__button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 10px 14px;
  border: 0;
  border-radius: 999px;
  background: rgba(53, 120, 255, 0.1);
  color: var(--wx-accent);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
}

.wx-home-list,
.wx-home-coupons {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.wx-home-coupon {
  display: grid;
  gap: 10px;
  padding: 16px;
  border-radius: 22px;
  background: linear-gradient(135deg, rgba(255, 107, 53, 0.08), rgba(53, 120, 255, 0.06));
}

.wx-home-coupon__eyebrow {
  color: var(--wx-accent);
  font-size: 12px;
  font-weight: 700;
}

.wx-home-coupon strong {
  display: block;
  margin-top: 8px;
  color: var(--wx-text);
  font-size: 18px;
}

.wx-home-coupon p {
  margin: 8px 0 0;
  color: var(--wx-text-soft);
  font-size: 13px;
  line-height: 1.7;
}

.wx-home-coupon__price {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--wx-primary-deep);
  font-size: 22px;
  font-weight: 800;
}

.wx-home-coupon small {
  color: var(--wx-text-muted);
  font-size: 12px;
}
</style>
