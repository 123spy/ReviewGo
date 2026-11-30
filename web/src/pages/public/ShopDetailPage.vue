<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import { ChatLineRound, Collection, Star } from '@element-plus/icons-vue';
import CouponCard from '@/components/business/CouponCard.vue';
import { orderApi, shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CommentVO, CouponVO, FavoriteVO, ShopRatingVO, ShopVO } from '@/types/models';
import { ensureArray, formatDateTime, formatNumber, getCoverImage } from '@/utils/format';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();

const loading = ref(false);
const shop = ref<ShopVO | null>(null);
const coupons = ref<CouponVO[]>([]);
const comments = ref<CommentVO[]>([]);
const ratings = ref<ShopRatingVO[]>([]);
const favoriteRecord = ref<FavoriteVO | null>(null);
const currentRating = ref<ShopRatingVO | null>(null);

const commentForm = reactive({ content: '' });
const ratingScore = ref(5);
const shopId = Number(route.params.id);

const mediaList = computed(() => ensureArray(shop.value?.mediaList));
const scoreSummary = computed(() => {
  const total = ratings.value.length || Number(shop.value?.ratingCount || 0);
  return {
    score: Number(shop.value?.avgScore || 0).toFixed(1),
    count: total,
  };
});

function requireLogin() {
  if (authStore.isLoggedIn) {
    return true;
  }
  router.push({ name: 'login', query: { redirect: route.fullPath } });
  return false;
}

async function loadDetail() {
  loading.value = true;
  try {
    const [shopDetail, couponPage, commentPage, ratingPage] = await Promise.all([
      shopApi.getShopDetail(shopId),
      shopApi.listCoupons({
        current: 1,
        pageSize: 50,
        shopId,
        status: 1,
        sortField: 'id',
        sortOrder: 'descend',
      }),
      shopApi.listComments({
        current: 1,
        pageSize: 20,
        shopId,
        status: 0,
        sortField: 'id',
        sortOrder: 'descend',
      }),
      shopApi.listRatings({
        current: 1,
        pageSize: 20,
        shopId,
        sortField: 'id',
        sortOrder: 'descend',
      }),
    ]);

    shop.value = shopDetail;
    coupons.value = couponPage.records;
    comments.value = commentPage.records;
    ratings.value = ratingPage.records;

    if (authStore.currentUser?.id) {
      const [favoritePage, ratingSelfPage] = await Promise.all([
        shopApi.listFavorites({
          current: 1,
          pageSize: 1,
          userId: authStore.currentUser.id,
          shopId,
        }),
        shopApi.listRatings({
          current: 1,
          pageSize: 1,
          userId: authStore.currentUser.id,
          shopId,
        }),
      ]);

      favoriteRecord.value = favoritePage.records[0] || null;
      currentRating.value = ratingSelfPage.records[0] || null;
      if (currentRating.value?.score) {
        ratingScore.value = currentRating.value.score;
      }
    }
  } finally {
    loading.value = false;
  }
}

async function handleFavorite() {
  if (!requireLogin()) {
    return;
  }

  if (favoriteRecord.value?.id) {
    await shopApi.revokeFavorite(favoriteRecord.value.id);
    ElMessage.success('已取消收藏');
  } else {
    await shopApi.submitFavorite({ shopId });
    ElMessage.success('收藏成功');
  }

  await loadDetail();
}

async function handleCommentSubmit() {
  if (!requireLogin()) {
    return;
  }
  if (!commentForm.content.trim()) {
    ElMessage.warning('请输入评论内容');
    return;
  }
  await shopApi.submitComment({ shopId, content: commentForm.content.trim() });
  ElMessage.success('评论已提交');
  commentForm.content = '';
  await loadDetail();
}

async function handleCommentDelete(comment: CommentVO) {
  await shopApi.revokeComment(comment.id);
  ElMessage.success('评论已删除');
  await loadDetail();
}

async function handleRatingSubmit() {
  if (!requireLogin()) {
    return;
  }
  await shopApi.submitRating({ shopId, score: ratingScore.value });
  ElMessage.success('评分成功');
  await loadDetail();
}

async function handleRatingRevoke() {
  if (!currentRating.value) {
    return;
  }
  await shopApi.revokeRating(currentRating.value.id);
  ElMessage.success('已撤销评分');
  await loadDetail();
}

async function handleBuy(coupon: CouponVO) {
  if (!requireLogin()) {
    return;
  }
  await orderApi.submitOrder({ shopId, couponId: coupon.id });
  ElMessage.success(coupon.type === 2 ? '已经进入抢购流程' : '订单已创建');
  await router.push('/dashboard/orders');
}

onMounted(loadDetail);
</script>

<template>
  <div v-if="shop" class="container shop-detail">
    <el-skeleton :rows="12" animated :loading="loading">
      <section class="shop-detail__top surface">
        <div class="shop-detail__gallery">
          <img :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
          <div v-if="mediaList.length > 1" class="shop-detail__gallery-grid">
            <template v-for="media in mediaList.slice(1, 5)" :key="media.id">
              <img v-if="media.type === 1" :src="media.url" :alt="media.fileName" />
              <video v-else-if="media.type === 2" :src="media.url" controls preload="metadata" />
            </template>
          </div>
        </div>

        <div class="shop-detail__summary">
          <div class="shop-detail__summary-head">
            <div>
              <span class="shop-detail__city">{{ shop.city || '附近好店' }}</span>
              <h1>{{ shop.name }}</h1>
            </div>
            <el-button type="primary" round @click="handleFavorite">
              <el-icon><Collection /></el-icon>
              {{ favoriteRecord ? '取消收藏' : '收藏店铺' }}
            </el-button>
          </div>

          <div class="shop-detail__score">
            <strong>{{ scoreSummary.score }}</strong>
            <div>
              <span>综合评分</span>
              <small>{{ scoreSummary.count }} 人评分 · {{ formatNumber(shop.commentCount) }} 条评价</small>
            </div>
          </div>

          <p class="shop-detail__desc">{{ shop.description || '先看评价、地址和优惠，再决定值不值得去。' }}</p>

          <div class="shop-detail__meta">
            <span>地址：{{ shop.address || '地址待补充' }}</span>
            <span>收藏：{{ formatNumber(shop.favoriteCount) }}</span>
            <span>浏览：{{ formatNumber(shop.viewCount) }}</span>
          </div>

          <div class="shop-detail__rate-box">
            <div class="shop-detail__rate-top">
              <strong>给这家店打分</strong>
              <el-button v-if="currentRating" text type="danger" @click="handleRatingRevoke">撤销评分</el-button>
            </div>
            <el-rate v-model="ratingScore" />
            <el-button type="primary" round @click="handleRatingSubmit">
              <el-icon><Star /></el-icon>
              提交评分
            </el-button>
          </div>
        </div>
      </section>

      <section class="shop-detail__body page-block">
        <div class="shop-detail__main">
          <div class="surface shop-detail__panel">
            <div class="shop-detail__panel-head">
              <h2>可买优惠</h2>
              <span>{{ coupons.length }} 张</span>
            </div>
            <div v-if="coupons.length" class="shop-detail__coupon-list">
              <CouponCard v-for="coupon in coupons" :key="coupon.id" :coupon="coupon" compact @buy="handleBuy" />
            </div>
            <el-empty v-else description="当前没有可购买的优惠券" />
          </div>

          <div class="surface shop-detail__panel">
            <div class="shop-detail__panel-head">
              <h2>用户评价</h2>
              <el-button text @click="loadDetail">刷新</el-button>
            </div>

            <el-form label-position="top" class="shop-detail__comment-form">
              <el-form-item label="写下你的体验">
                <el-input
                  v-model="commentForm.content"
                  type="textarea"
                  :rows="4"
                  maxlength="300"
                  show-word-limit
                  placeholder="说说环境、味道和服务，给后面来的人一点参考。"
                />
              </el-form-item>
              <el-button type="primary" round @click="handleCommentSubmit">提交评论</el-button>
            </el-form>

            <div v-if="comments.length" class="shop-detail__comment-list">
              <article v-for="comment in comments" :key="comment.id" class="shop-detail__comment">
                <div class="shop-detail__comment-top">
                  <div>
                    <strong>{{ comment.userVO?.userName || comment.userVO?.userAccount || `用户 ${comment.userId}` }}</strong>
                    <span>{{ formatDateTime(comment.createTime) }}</span>
                  </div>
                  <el-button
                    v-if="authStore.currentUser?.id === comment.userId"
                    text
                    type="danger"
                    @click="handleCommentDelete(comment)"
                  >
                    删除
                  </el-button>
                </div>
                <p>{{ comment.content }}</p>
                <div class="shop-detail__comment-bottom">
                  <span><el-icon><ChatLineRound /></el-icon>{{ comment.likeCount || 0 }}</span>
                </div>
              </article>
            </div>

            <el-empty v-else description="还没有评论，去做第一个分享的人。" />
          </div>
        </div>

        <aside class="shop-detail__side">
          <div class="surface shop-detail__panel shop-detail__panel--sticky">
            <div class="shop-detail__panel-head">
              <h2>最新评分</h2>
              <span>{{ ratings.length }} 条</span>
            </div>
            <div v-if="ratings.length" class="shop-detail__rating-list">
              <article v-for="rating in ratings" :key="rating.id" class="shop-detail__rating">
                <div>
                  <strong>{{ rating.userVO?.userName || `用户 ${rating.userId}` }}</strong>
                  <small>{{ formatDateTime(rating.createTime) }}</small>
                </div>
                <span>{{ rating.score }} 分</span>
              </article>
            </div>
            <el-empty v-else description="还没有评分数据" />
          </div>
        </aside>
      </section>
    </el-skeleton>
  </div>
</template>

<style scoped lang="scss">
.shop-detail {
  padding-top: 20px;
}

.shop-detail__top {
  display: grid;
  grid-template-columns: 1.08fr 0.92fr;
  gap: 20px;
  padding: 24px;
}

.shop-detail__gallery {
  display: grid;
  gap: 14px;
}

.shop-detail__gallery > img {
  width: 100%;
  height: 360px;
  border-radius: 18px;
  object-fit: cover;
}

.shop-detail__gallery-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.shop-detail__gallery-grid img,
.shop-detail__gallery-grid video {
  width: 100%;
  height: 110px;
  border-radius: 14px;
  object-fit: cover;
  background: #000;
}

.shop-detail__summary {
  display: grid;
  align-content: start;
  gap: 18px;
}

.shop-detail__summary-head {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
}

.shop-detail__city {
  color: #ff7a00;
  font-size: 13px;
  font-weight: 700;
}

.shop-detail__summary-head h1 {
  margin: 10px 0 0;
  color: var(--color-title);
  font-size: clamp(32px, 4vw, 44px);
  line-height: 1.2;
}

.shop-detail__score {
  display: flex;
  gap: 14px;
  align-items: center;
  padding: 18px;
  border-radius: 16px;
  background: #fff8e8;
}

.shop-detail__score strong {
  color: #ff7a00;
  font-family: var(--font-display);
  font-size: 42px;
  line-height: 1;
}

.shop-detail__score span,
.shop-detail__score small {
  display: block;
}

.shop-detail__score span {
  color: var(--color-title);
  font-weight: 700;
}

.shop-detail__score small {
  margin-top: 6px;
  color: var(--color-body);
}

.shop-detail__desc {
  margin: 0;
  color: var(--color-body);
  line-height: 1.82;
}

.shop-detail__meta {
  display: grid;
  gap: 10px;
  color: var(--color-body);
  font-size: 14px;
}

.shop-detail__rate-box {
  display: grid;
  gap: 14px;
  padding: 18px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid rgba(255, 180, 0, 0.18);
}

.shop-detail__rate-top {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: center;
}

.shop-detail__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
}

.shop-detail__main,
.shop-detail__side {
  display: grid;
  gap: 20px;
}

.shop-detail__panel {
  padding: 22px;
}

.shop-detail__panel--sticky {
  position: sticky;
  top: 88px;
}

.shop-detail__panel-head {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: center;
}

.shop-detail__panel-head h2 {
  margin: 0;
  color: var(--color-title);
  font-size: 24px;
}

.shop-detail__panel-head span {
  color: var(--color-muted);
  font-size: 13px;
}

.shop-detail__coupon-list,
.shop-detail__comment-list,
.shop-detail__rating-list {
  display: grid;
  gap: 14px;
  margin-top: 18px;
}

.shop-detail__comment-form {
  margin-top: 18px;
}

.shop-detail__comment,
.shop-detail__rating {
  padding: 18px;
  border-radius: 16px;
  background: #fffaf0;
  border: 1px solid rgba(255, 180, 0, 0.16);
}

.shop-detail__comment-top,
.shop-detail__comment-bottom,
.shop-detail__rating {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.shop-detail__comment-top strong,
.shop-detail__rating strong {
  color: var(--color-title);
}

.shop-detail__comment-top span,
.shop-detail__rating small,
.shop-detail__comment-bottom span {
  color: var(--color-muted);
  font-size: 13px;
}

.shop-detail__comment p {
  margin: 12px 0;
  color: var(--color-body);
  line-height: 1.78;
}

.shop-detail__rating span {
  color: #ff7a00;
  font-weight: 700;
}

@media (max-width: 1180px) {
  .shop-detail__top,
  .shop-detail__body {
    grid-template-columns: 1fr;
  }

  .shop-detail__panel--sticky {
    position: static;
  }
}

@media (max-width: 768px) {
  .shop-detail__gallery-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .shop-detail__summary-head,
  .shop-detail__comment-top,
  .shop-detail__comment-bottom,
  .shop-detail__rating {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
