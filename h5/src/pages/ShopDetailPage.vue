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
const favoriteLoading = ref(false);
const favoriteRecordId = ref<number | null>(null);

const commentPreview = computed(() => comments.value.slice(0, 4));

async function loadDetail() {
  const shopId = Number(route.params.id);
  if (!shopId) {
    return;
  }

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
}

async function toggleFavorite() {
  if (!shop.value) {
    return;
  }

  if (!authStore.isLoggedIn) {
    router.push({ name: 'login', query: { redirect: route.fullPath } });
    return;
  }

  favoriteLoading.value = true;
  try {
    if (favoriteRecordId.value) {
      await shopApi.revokeFavorite(favoriteRecordId.value);
      favoriteRecordId.value = null;
      shop.value = { ...shop.value, isFavorite: false };
    } else {
      const favoriteId = await shopApi.submitFavorite({ shopId: shop.value.id });
      favoriteRecordId.value = favoriteId;
      shop.value = { ...shop.value, isFavorite: true };
    }
  } finally {
    favoriteLoading.value = false;
  }
}

onMounted(loadDetail);
</script>

<template>
  <div class="h5-page h5-detail-page">
    <div class="h5-detail-top">
      <button type="button" class="h5-secondary-button h5-detail-back" @click="router.back()">
        <el-icon><ArrowLeft /></el-icon>
        返回列表
      </button>
    </div>

    <section v-if="shop" class="h5-detail-hero h5-card">
      <img class="h5-detail-hero__image" :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
      <div class="h5-detail-hero__body">
        <div class="h5-detail-hero__meta">
          <span class="h5-pill">{{ shop.city || '附近店铺' }}</span>
          <span class="h5-detail-hero__score">
            <el-icon><StarFilled /></el-icon>
            {{ shop.avgScore || '4.8' }}
          </span>
        </div>
        <h1>{{ shop.name }}</h1>
        <p>{{ shop.description || '这家店目前还没有补充详细简介，可以先看看地址、优惠和用户评价。' }}</p>
        <div class="h5-detail-hero__stats">
          <span>{{ formatNumber(shop.commentCount) }} 条评价</span>
          <span>{{ formatNumber(shop.favoriteCount) }} 人收藏</span>
          <span>{{ formatNumber(shop.viewCount) }} 次浏览</span>
        </div>
        <div class="h5-detail-hero__address">
          <el-icon><Location /></el-icon>
          <span>{{ shop.address || '地址暂未完善' }}</span>
        </div>
        <div class="h5-detail-hero__actions">
          <button type="button" class="h5-primary-button" :disabled="favoriteLoading" @click="toggleFavorite">
            {{ shop.isFavorite ? '已收藏' : '收藏店铺' }}
          </button>
          <button type="button" class="h5-secondary-button" @click="router.push({ name: 'discover' })">继续逛店铺</button>
        </div>
      </div>
    </section>

    <section class="h5-detail-grid">
      <article class="h5-card h5-detail-panel">
        <div class="h5-detail-panel__head">
          <h2 class="h5-section-title">优惠券</h2>
          <p class="h5-section-copy">把门店优惠整理成更适合网页扫读的列表。</p>
        </div>
        <div v-if="coupons.length" class="h5-detail-coupon-list">
          <article v-for="coupon in coupons" :key="coupon.id" class="h5-detail-coupon">
            <div>
              <strong>{{ coupon.title || '门店优惠券' }}</strong>
              <p>{{ coupon.description || '适合先领取，再到店使用。' }}</p>
            </div>
            <div class="h5-detail-coupon__price">
              <el-icon><Tickets /></el-icon>
              {{ formatCurrency(coupon.discountPrice || coupon.price) }}
            </div>
          </article>
        </div>
        <div v-else class="h5-empty">这家店暂时还没有可领取的优惠券。</div>
      </article>

      <article class="h5-card h5-detail-panel">
        <div class="h5-detail-panel__head">
          <h2 class="h5-section-title">最新评论</h2>
          <p class="h5-section-copy">优先看最近用户的真实反馈。</p>
        </div>
        <div v-if="commentPreview.length" class="h5-detail-comment-list">
          <article v-for="comment in commentPreview" :key="comment.id" class="h5-detail-comment h5-soft-card">
            <div class="h5-detail-comment__head">
              <strong>{{ comment.userVO?.userName || '匿名用户' }}</strong>
              <span>{{ comment.shopVO?.name || shop?.name }}</span>
            </div>
            <p>{{ comment.content || '暂无文字评价。' }}</p>
          </article>
        </div>
        <div v-else class="h5-empty">暂时还没有公开评价，可以稍后再来看。</div>
      </article>
    </section>

    <section class="h5-card h5-detail-panel">
      <div class="h5-detail-panel__head">
        <h2 class="h5-section-title">评分概览</h2>
        <p class="h5-section-copy">保留最直观的用户评分信息，不堆复杂表格。</p>
      </div>
      <div v-if="ratings.length" class="h5-detail-rating-list">
        <div v-for="rating in ratings.slice(0, 6)" :key="rating.id" class="h5-detail-rating">
          <div>
            <strong>{{ rating.userVO?.userName || '用户' }}</strong>
            <span>{{ rating.shopVO?.name || shop?.name }}</span>
          </div>
          <span class="h5-detail-rating__score">
            <el-icon><ChatDotRound /></el-icon>
            {{ rating.score || 0 }} 分
          </span>
        </div>
      </div>
      <div v-else class="h5-empty">这家店还没有评分记录。</div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.h5-detail-top {
  display: flex;
  justify-content: flex-start;
}

.h5-detail-back {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 12px 16px;
}

.h5-detail-hero {
  display: grid;
  grid-template-columns: minmax(360px, 0.95fr) minmax(0, 1fr);
  overflow: hidden;
}

.h5-detail-hero__image {
  width: 100%;
  height: 100%;
  min-height: 420px;
  object-fit: cover;
}

.h5-detail-hero__body {
  display: grid;
  gap: 16px;
  align-content: start;
  padding: 28px;
}

.h5-detail-hero__meta,
.h5-detail-hero__stats {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
}

.h5-detail-hero__score {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #ff8a00;
  font-size: 14px;
  font-weight: 800;
}

.h5-detail-hero h1 {
  margin: 0;
  color: var(--h5-text);
  font-family: 'Outfit', 'Noto Sans SC', sans-serif;
  font-size: 40px;
  line-height: 1.08;
}

.h5-detail-hero p {
  margin: 0;
  color: var(--h5-text-soft);
  font-size: 15px;
  line-height: 1.8;
}

.h5-detail-hero__stats {
  color: var(--h5-text-muted);
  font-size: 13px;
  font-weight: 700;
}

.h5-detail-hero__address {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--h5-text-soft);
}

.h5-detail-hero__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.h5-detail-hero__actions button {
  padding: 14px 20px;
}

.h5-detail-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.h5-detail-panel {
  padding: 26px;
}

.h5-detail-coupon-list,
.h5-detail-comment-list,
.h5-detail-rating-list {
  display: grid;
  gap: 14px;
  margin-top: 22px;
}

.h5-detail-coupon {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 18px;
  border-radius: 20px;
  background: linear-gradient(135deg, rgba(255, 111, 60, 0.1), rgba(47, 118, 255, 0.06));
}

.h5-detail-coupon strong,
.h5-detail-comment strong,
.h5-detail-rating strong {
  color: var(--h5-text);
}

.h5-detail-coupon p,
.h5-detail-comment p {
  margin: 8px 0 0;
  color: var(--h5-text-soft);
  font-size: 14px;
  line-height: 1.7;
}

.h5-detail-coupon__price,
.h5-detail-rating__score {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--h5-primary-deep);
  font-size: 16px;
  font-weight: 800;
  white-space: nowrap;
}

.h5-detail-comment {
  padding: 18px;
}

.h5-detail-comment__head,
.h5-detail-rating {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.h5-detail-comment__head span,
.h5-detail-rating span {
  color: var(--h5-text-muted);
  font-size: 12px;
}

.h5-detail-rating {
  padding: 14px 0;
  border-bottom: 1px solid rgba(24, 32, 45, 0.06);
}

.h5-detail-rating:last-child {
  padding-bottom: 0;
  border-bottom: 0;
}

@media (max-width: 1100px) {
  .h5-detail-hero,
  .h5-detail-grid {
    grid-template-columns: 1fr;
  }

  .h5-detail-hero__image {
    min-height: 320px;
  }
}

@media (max-width: 640px) {
  .h5-detail-panel,
  .h5-detail-hero__body {
    padding: 20px;
  }

  .h5-detail-hero h1 {
    font-size: 32px;
  }

  .h5-detail-coupon,
  .h5-detail-comment__head,
  .h5-detail-rating {
    align-items: start;
    flex-direction: column;
  }
}
</style>
