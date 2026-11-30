<script setup lang="ts">
import { Search, Tickets } from '@element-plus/icons-vue';
import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { commonApi, shopApi } from '@/api/services';
import type { CategoryVO, CouponVO, ShopVO } from '@/types/models';
import { formatCurrency, formatNumber, getCoverImage } from '@/utils/format';
import H5SectionHeader from '@/components/H5SectionHeader.vue';
import H5ShopCard from '@/components/H5ShopCard.vue';

const router = useRouter();

const categories = ref<CategoryVO[]>([]);
const hotShops = ref<ShopVO[]>([]);
const nearbyShops = ref<ShopVO[]>([]);
const featuredCoupons = ref<CouponVO[]>([]);

const searchForm = reactive({
  keyword: '',
});

const bannerShop = computed(() => hotShops.value[0]);
const quickCategories = computed(() => categories.value.slice(0, 8));
const showcaseShops = computed(() => hotShops.value.slice(0, 6));
const hasNearbyShops = computed(() => nearbyShops.value.length > 0);

async function loadPage() {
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
}

function searchShops() {
  router.push({
    name: 'discover',
    query: searchForm.keyword.trim() ? { keyword: searchForm.keyword.trim() } : undefined,
  });
}

function openCategory(categoryId?: number) {
  router.push({
    name: 'discover',
    query: categoryId ? { categoryId: String(categoryId) } : undefined,
  });
}

async function locateNearby() {
  if (!navigator.geolocation) {
    nearbyShops.value = [];
    return;
  }

  navigator.geolocation.getCurrentPosition(
    async (position) => {
      try {
        const { longitude, latitude } = position.coords;
        nearbyShops.value = await shopApi.getNearShops({
          longitude,
          latitude,
          distance: 5000,
        });
      } catch {
        nearbyShops.value = [];
      }
    },
    () => {
      nearbyShops.value = [];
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
  <div class="h5-page h5-home-page">
    <section class="h5-home-hero h5-card">
      <div class="h5-home-hero__copy">
        <span class="h5-pill">Web Edition</span>
        <h1>把附近好店、优惠和口碑信息，整理成更适合网页浏览的发现首页。</h1>
        <p>
          在一页里先看到热门店铺、附近推荐和可直接领取的优惠券。
          这版按正常网页浏览体验重排，不再展示多余的定位过程信息。
        </p>
        <div class="h5-home-hero__search">
          <label>
            <el-icon><Search /></el-icon>
            <input v-model="searchForm.keyword" type="text" placeholder="搜索店铺、地址或关键词" @keyup.enter="searchShops" />
          </label>
          <button type="button" class="h5-primary-button" @click="searchShops">开始搜索</button>
        </div>
        <div class="h5-home-hero__stats">
          <article>
            <strong>{{ formatNumber(categories.length) }}</strong>
            <span>店铺分类</span>
          </article>
          <article>
            <strong>{{ formatNumber(hotShops.length) }}</strong>
            <span>热门推荐</span>
          </article>
          <article>
            <strong>{{ formatNumber(featuredCoupons.length) }}</strong>
            <span>精选优惠</span>
          </article>
        </div>
      </div>

      <router-link
        v-if="bannerShop"
        :to="{ name: 'shop-detail', params: { id: bannerShop.id } }"
        class="h5-home-hero__feature"
      >
        <img :src="getCoverImage(bannerShop.coverImage || bannerShop.mediaList?.[0]?.url)" :alt="bannerShop.name" />
        <div class="h5-home-hero__feature-body">
          <span>{{ bannerShop.city || '本周精选' }}</span>
          <strong>{{ bannerShop.name }}</strong>
          <p>{{ bannerShop.description || bannerShop.address || '点击查看完整店铺信息、优惠和用户评价。' }}</p>
        </div>
      </router-link>
    </section>

    <section class="h5-card h5-home-block">
      <H5SectionHeader title="分类速览" caption="先选一个方向，再去细看店铺列表。" />
      <div class="h5-home-categories">
        <button type="button" class="h5-home-categories__item is-all" @click="openCategory()">全部店铺</button>
        <button
          v-for="category in quickCategories"
          :key="category.id"
          type="button"
          class="h5-home-categories__item"
          @click="openCategory(category.id)"
        >
          {{ category.name }}
        </button>
      </div>
    </section>

    <section v-if="hasNearbyShops" class="h5-card h5-home-block">
      <H5SectionHeader title="附近推荐" caption="优先展示离你更近、评分更值得看的店。" />
      <div class="h5-home-grid">
        <H5ShopCard v-for="shop in nearbyShops.slice(0, 3)" :key="shop.id" :shop="shop" />
      </div>
    </section>

    <section class="h5-card h5-home-block">
      <H5SectionHeader title="热门店铺" caption="适合第一次打开时先看人气和评分。" action-text="查看全部" @action="router.push({ name: 'discover' })" />
      <div class="h5-home-grid">
        <H5ShopCard v-for="shop in showcaseShops" :key="shop.id" :shop="shop" />
      </div>
    </section>

    <section class="h5-card h5-home-block">
      <H5SectionHeader title="精选优惠券" caption="把优惠信息整理成网页里更好扫读的卡片。" />
      <div class="h5-home-coupons">
        <article v-for="coupon in featuredCoupons" :key="coupon.id" class="h5-home-coupon">
          <div>
            <span class="h5-home-coupon__eyebrow">券 #{{ coupon.id }}</span>
            <strong>{{ coupon.title || '门店优惠券' }}</strong>
            <p>{{ coupon.description || '适合收藏后到店使用，适用时间和价格都能一眼看到。' }}</p>
          </div>
          <div class="h5-home-coupon__price">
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
.h5-home-hero,
.h5-home-block {
  padding: 28px;
}

.h5-home-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(360px, 0.9fr);
  gap: 28px;
  background:
    radial-gradient(circle at top right, rgba(47, 118, 255, 0.16), transparent 30%),
    radial-gradient(circle at top left, rgba(255, 132, 67, 0.22), transparent 36%),
    linear-gradient(180deg, #fff8f2 0%, #fff 100%);
}

.h5-home-hero__copy h1 {
  margin: 18px 0 0;
  color: var(--h5-text);
  font-family: 'Outfit', 'Noto Sans SC', sans-serif;
  font-size: 46px;
  line-height: 1.08;
  letter-spacing: -0.05em;
}

.h5-home-hero__copy p {
  max-width: 640px;
  margin: 18px 0 0;
  color: var(--h5-text-soft);
  font-size: 16px;
  line-height: 1.85;
}

.h5-home-hero__search {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px;
  gap: 12px;
  margin-top: 24px;
}

.h5-home-hero__search label {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  border: 1px solid rgba(24, 32, 45, 0.06);
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.9);
}

.h5-home-hero__search input {
  width: 100%;
  height: 56px;
  border: 0;
  outline: none;
  background: transparent;
}

.h5-home-hero__stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-top: 24px;
}

.h5-home-hero__stats article {
  padding: 18px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(24, 32, 45, 0.05);
}

.h5-home-hero__stats strong {
  display: block;
  color: var(--h5-text);
  font-size: 28px;
  font-weight: 800;
}

.h5-home-hero__stats span {
  display: block;
  margin-top: 6px;
  color: var(--h5-text-muted);
  font-size: 13px;
}

.h5-home-hero__feature {
  overflow: hidden;
  border-radius: 24px;
  min-height: 100%;
  background: #fff;
  border: 1px solid rgba(24, 32, 45, 0.06);
  box-shadow: 0 18px 42px rgba(27, 35, 49, 0.12);
}

.h5-home-hero__feature img {
  width: 100%;
  height: 320px;
  object-fit: cover;
}

.h5-home-hero__feature-body {
  padding: 22px;
}

.h5-home-hero__feature-body span {
  color: var(--h5-accent);
  font-size: 13px;
  font-weight: 700;
}

.h5-home-hero__feature-body strong {
  display: block;
  margin-top: 10px;
  color: var(--h5-text);
  font-size: 28px;
  font-weight: 800;
}

.h5-home-hero__feature-body p {
  margin: 12px 0 0;
  color: var(--h5-text-soft);
  font-size: 14px;
  line-height: 1.75;
}

.h5-home-categories {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 18px;
}

.h5-home-categories__item {
  padding: 12px 18px;
  border: 0;
  border-radius: 999px;
  background: #eff3f8;
  color: var(--h5-text-soft);
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
}

.h5-home-categories__item.is-all {
  background: linear-gradient(135deg, var(--h5-primary), #ff8d53);
  color: #fff;
}

.h5-home-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
  margin-top: 22px;
}

.h5-home-coupons {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-top: 22px;
}

.h5-home-coupon {
  display: grid;
  gap: 10px;
  padding: 20px;
  border-radius: 22px;
  background: linear-gradient(135deg, rgba(255, 111, 60, 0.08), rgba(47, 118, 255, 0.06));
}

.h5-home-coupon__eyebrow {
  color: var(--h5-accent);
  font-size: 12px;
  font-weight: 700;
}

.h5-home-coupon strong {
  display: block;
  margin-top: 8px;
  color: var(--h5-text);
  font-size: 18px;
}

.h5-home-coupon p {
  margin: 8px 0 0;
  color: var(--h5-text-soft);
  font-size: 14px;
  line-height: 1.75;
}

.h5-home-coupon__price {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--h5-primary-deep);
  font-size: 22px;
  font-weight: 800;
}

.h5-home-coupon small {
  color: var(--h5-text-muted);
  font-size: 12px;
}

@media (max-width: 1100px) {
  .h5-home-hero {
    grid-template-columns: 1fr;
  }

  .h5-home-grid,
  .h5-home-coupons {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .h5-home-hero,
  .h5-home-block {
    padding: 20px;
  }

  .h5-home-hero__copy h1 {
    font-size: 34px;
  }

  .h5-home-hero__search,
  .h5-home-grid,
  .h5-home-coupons,
  .h5-home-hero__stats {
    grid-template-columns: 1fr;
  }
}
</style>
