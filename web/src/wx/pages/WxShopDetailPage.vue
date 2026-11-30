<script setup lang="ts">
import { ArrowLeft, ChatDotRound, Location, StarFilled, Tickets } from '@element-plus/icons-vue';
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CommentVO, CouponVO, ShopRatingVO, ShopVO } from '@/types/models';
import { formatCurrency, formatNumber, getCoverImage } from '@/utils/format';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();

const shop = ref<ShopVO | null>(null);
const coupons = ref<CouponVO[]>([]);
const comments = ref<CommentVO[]>([]);
const ratings = ref<ShopRatingVO[]>([]);
const loading = ref(false);
const favoriteLoading = ref(false);
const favoriteRecordId = ref<number | null>(null);

const commentPreview = computed(() => comments.value.slice(0, 4));

async function loadDetail() {
  const shopId = Number(route.params.id);
  if (!shopId) {
    return;
  }

  loading.value = true;
  try {
    const [shopDetail, couponPage, commentPage, ratingPage] = await Promise.all([
      shopApi.getShopDetail(shopId),
      shopApi.listCoupons({ current: 1, pageSize: 4, shopId, status: 1, sortField: 'id', sortOrder: 'descend' }),
      shopApi.listComments({ current: 1, pageSize: 6, shopId, status: 0, sortField: 'id', sortOrder: 'descend' }),
      shopApi.listRatings({ current: 1, pageSize: 6, shopId, sortField: 'id', sortOrder: 'descend' }),
    ]);

    shop.value = shopDetail;
    coupons.value = couponPage.records;
    comments.value = commentPage.records;
    ratings.value = ratingPage.records;

    if (authStore.isLoggedIn) {
      const favoritePage = await shopApi.listFavorites({
        current: 1,
        pageSize: 1,
        shopId,
        sortField: 'id',
        sortOrder: 'descend',
      });
      favoriteRecordId.value = favoritePage.records[0]?.id ?? null;
    }
  } finally {
    loading.value = false;
  }
}

async function toggleFavorite() {
  if (!shop.value) {
    return;
  }
  if (!authStore.isLoggedIn) {
    router.push({ name: 'wx-login', query: { redirect: route.fullPath } });
    return;
  }

  favoriteLoading.value = true;
  try {
    if (favoriteRecordId.value) {
      await shopApi.revokeFavorite(favoriteRecordId.value);
      favoriteRecordId.value = null;
      shop.value = { ...shop.value, isFavorite: false };
    } else {
      const id = await shopApi.submitFavorite({ shopId: shop.value.id });
      favoriteRecordId.value = id;
      shop.value = { ...shop.value, isFavorite: true };
    }
  } finally {
    favoriteLoading.value = false;
  }
}

onMounted(loadDetail);
</script>

<template>
  <div class="wx-page wx-detail-page">
    <section v-if="shop" class="wx-detail-hero wx-card">
      <button type="button" class="wx-detail-back" @click="router.back()">
        <el-icon><ArrowLeft /></el-icon>
      </button>
      <img class="wx-detail-hero__image" :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
      <div class="wx-detail-hero__body">
        <div class="wx-detail-hero__meta">
          <span class="wx-pill">{{ shop.city || '附近店铺' }}</span>
          <span class="wx-detail-hero__score">
            <el-icon><StarFilled /></el-icon>
            {{ shop.avgScore || '4.8' }}
          </span>
        </div>
        <h1>{{ shop.name }}</h1>
        <p>{{ shop.description || '这家店目前还没有详细简介，先看看优惠和评价。' }}</p>
        <div class="wx-detail-hero__stats">
          <span>{{ formatNumber(shop.commentCount) }} 评价</span>
          <span>{{ formatNumber(shop.favoriteCount) }} 收藏</span>
          <span>{{ formatNumber(shop.viewCount) }} 浏览</span>
        </div>
        <div class="wx-detail-hero__actions">
          <button type="button" class="wx-safe-button wx-detail-hero__favorite" :disabled="favoriteLoading" @click="toggleFavorite">
            {{ shop.isFavorite ? '已收藏' : '收藏店铺' }}
          </button>
          <button type="button" class="wx-detail-hero__ghost" @click="router.push({ name: 'wx-discover' })">
            继续逛逛
          </button>
        </div>
      </div>
    </section>

    <section v-if="shop" class="wx-card wx-detail-panel">
      <div class="wx-detail-address">
        <div>
          <strong>店铺地址</strong>
          <p>{{ shop.address || '地址暂未完善' }}</p>
        </div>
        <el-icon><Location /></el-icon>
      </div>
    </section>

    <section class="wx-card wx-detail-panel">
      <div class="wx-detail-panel__head">
        <h2 class="wx-section-title">优惠券</h2>
        <p class="wx-section-copy">移动端更适合直接卡片化浏览，价格一眼就能看清。</p>
      </div>
      <div v-if="coupons.length" class="wx-detail-coupon-list">
        <article v-for="coupon in coupons" :key="coupon.id" class="wx-detail-coupon">
          <div>
            <strong>{{ coupon.title || '门店优惠券' }}</strong>
            <p>{{ coupon.description || '适合先领后用。' }}</p>
          </div>
          <div class="wx-detail-coupon__price">
            <el-icon><Tickets /></el-icon>
            {{ formatCurrency(coupon.discountPrice || coupon.price) }}
          </div>
        </article>
      </div>
      <div v-else class="wx-empty">这家店暂时还没有上架可领取的优惠券。</div>
    </section>

    <section class="wx-card wx-detail-panel">
      <div class="wx-detail-panel__head">
        <h2 class="wx-section-title">最新评价</h2>
        <p class="wx-section-copy">优先保留最近用户的真实反馈，阅读节奏更像移动端 feed。</p>
      </div>
      <div v-if="commentPreview.length" class="wx-detail-comment-list">
        <article v-for="comment in commentPreview" :key="comment.id" class="wx-detail-comment wx-soft-card">
          <div class="wx-detail-comment__head">
            <strong>{{ comment.userVO?.userName || '匿名用户' }}</strong>
            <span>{{ comment.shopVO?.name || shop?.name }}</span>
          </div>
          <p>{{ comment.content || '暂无文字评价。' }}</p>
        </article>
      </div>
      <div v-else class="wx-empty">暂时还没有公开评价，可以过段时间再来看看。</div>
    </section>

    <section class="wx-card wx-detail-panel">
      <div class="wx-detail-panel__head">
        <h2 class="wx-section-title">评分概览</h2>
        <p class="wx-section-copy">评分列表保留最直观的用户打分，不把手机屏幕塞满表格。</p>
      </div>
      <div v-if="ratings.length" class="wx-detail-rating-list">
        <div v-for="rating in ratings.slice(0, 5)" :key="rating.id" class="wx-detail-rating">
          <div>
            <strong>{{ rating.userVO?.userName || '用户' }}</strong>
            <span>{{ rating.shopVO?.name || shop?.name }}</span>
          </div>
          <span class="wx-detail-rating__score">
            <el-icon><ChatDotRound /></el-icon>
            {{ rating.score || 0 }} 分
          </span>
        </div>
      </div>
      <div v-else class="wx-empty">这家店还没有评分记录。</div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.wx-detail-page {
  padding-top: 0;
}

.wx-detail-hero {
  overflow: hidden;
  padding: 0;
}

.wx-detail-back {
  position: absolute;
  top: 16px;
  left: 16px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border: 0;
  border-radius: 999px;
  background: rgba(13, 18, 25, 0.56);
  color: #fff;
}

.wx-detail-hero__image {
  width: 100%;
  height: 260px;
  object-fit: cover;
}

.wx-detail-hero__body,
.wx-detail-panel {
  padding: 18px;
}

.wx-detail-hero__meta,
.wx-detail-hero__stats {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.wx-detail-hero__score {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #ff8a00;
  font-size: 14px;
  font-weight: 800;
}

.wx-detail-hero h1 {
  margin: 14px 0 0;
  color: var(--wx-text);
  font-size: 28px;
  line-height: 1.14;
}

.wx-detail-hero p {
  margin: 12px 0 0;
  color: var(--wx-text-soft);
  font-size: 14px;
  line-height: 1.7;
}

.wx-detail-hero__stats {
  margin-top: 14px;
  color: var(--wx-text-muted);
  font-size: 13px;
  font-weight: 700;
}

.wx-detail-hero__actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-top: 18px;
}

.wx-detail-hero__favorite,
.wx-detail-hero__ghost {
  height: 46px;
}

.wx-detail-hero__ghost {
  border: 0;
  border-radius: 999px;
  background: #eff4fc;
  color: var(--wx-text);
  font: inherit;
  font-weight: 700;
}

.wx-detail-address {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.wx-detail-address strong {
  color: var(--wx-text);
  font-size: 16px;
}

.wx-detail-address p {
  margin: 8px 0 0;
  color: var(--wx-text-soft);
  font-size: 13px;
  line-height: 1.6;
}

.wx-detail-panel__head p {
  max-width: 240px;
}

.wx-detail-coupon-list,
.wx-detail-comment-list,
.wx-detail-rating-list {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.wx-detail-coupon {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: center;
  padding: 16px;
  border-radius: 20px;
  background: linear-gradient(135deg, rgba(255, 107, 53, 0.1), rgba(53, 120, 255, 0.06));
}

.wx-detail-coupon strong,
.wx-detail-comment strong,
.wx-detail-rating strong {
  color: var(--wx-text);
}

.wx-detail-coupon p,
.wx-detail-comment p {
  margin: 8px 0 0;
  color: var(--wx-text-soft);
  font-size: 13px;
  line-height: 1.7;
}

.wx-detail-coupon__price,
.wx-detail-rating__score {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--wx-primary-deep);
  font-size: 16px;
  font-weight: 800;
  white-space: nowrap;
}

.wx-detail-comment {
  padding: 16px;
}

.wx-detail-comment__head,
.wx-detail-rating {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  align-items: center;
}

.wx-detail-comment__head span,
.wx-detail-rating span {
  color: var(--wx-text-muted);
  font-size: 12px;
}

.wx-detail-rating {
  padding: 14px 0;
  border-bottom: 1px solid rgba(16, 19, 26, 0.06);
}

.wx-detail-rating:last-child {
  padding-bottom: 0;
  border-bottom: 0;
}

.wx-detail-rating strong {
  display: block;
  margin-bottom: 4px;
}
</style>
