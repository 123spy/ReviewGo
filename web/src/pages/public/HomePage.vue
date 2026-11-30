<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { Search } from '@element-plus/icons-vue';
import { useRouter } from 'vue-router';
import CouponCard from '@/components/business/CouponCard.vue';
import ShopCard from '@/components/business/ShopCard.vue';
import { commonApi, shopApi } from '@/api/services';
import type { CategoryVO, CommentVO, CouponVO, ShopVO } from '@/types/models';
import { CITY_OPTIONS } from '@/utils/constants';
import { formatDateTime, formatNumber, getCoverImage } from '@/utils/format';

const router = useRouter();

const loading = ref(false);
const hotShops = ref<ShopVO[]>([]);
const popularShops = ref<ShopVO[]>([]);
const categories = ref<CategoryVO[]>([]);
const featuredCoupons = ref<CouponVO[]>([]);
const latestComments = ref<CommentVO[]>([]);

const searchForm = reactive({
  keyword: '',
  city: '',
});

const bannerShop = computed(() => hotShops.value[0] || popularShops.value[0] || null);
const recommendationShops = computed(() => {
  const source = [...hotShops.value, ...popularShops.value];
  return source.filter((item, index, arr) => arr.findIndex((shop) => shop.id === item.id) === index).slice(0, 8);
});
const quickCategories = computed(() => categories.value.slice(0, 10));

async function loadData() {
  loading.value = true;
  try {
    const [hotShopList, popularShopPage, categoryList, couponPage, commentPage] = await Promise.all([
      shopApi.getHotShops(),
      shopApi.listShops({
        current: 1,
        pageSize: 8,
        businessStatus: 1,
        auditStatus: 1,
        sortField: 'favoriteCount',
        sortOrder: 'descend',
      }),
      commonApi.getCategories(),
      shopApi.listCoupons({
        current: 1,
        pageSize: 4,
        status: 1,
        sortField: 'id',
        sortOrder: 'descend',
      }),
      shopApi.listComments({
        current: 1,
        pageSize: 6,
        status: 0,
        sortField: 'id',
        sortOrder: 'descend',
      }),
    ]);

    hotShops.value = hotShopList;
    popularShops.value = popularShopPage.records;
    categories.value = categoryList;
    featuredCoupons.value = couponPage.records;
    latestComments.value = commentPage.records;
  } finally {
    loading.value = false;
  }
}

function goToShops(extraQuery: Record<string, string> = {}) {
  const query: Record<string, string> = { ...extraQuery };
  const keyword = searchForm.keyword.trim();
  if (keyword) {
    query.keyword = keyword;
  }
  if (searchForm.city) {
    query.city = searchForm.city;
  }
  router.push({ name: 'shops', query });
}

function openCategory(category: CategoryVO) {
  router.push({
    name: 'shops',
    query: {
      categoryId: String(category.id),
    },
  });
}

onMounted(loadData);
</script>

<template>
  <div class="home-page">
    <section class="home-banner">
      <div class="container home-banner__inner">
        <div class="home-banner__main">
          <h1>先看评价，再决定今天去哪家店。</h1>
          <p>附近高分店、大家常去的热门店和能直接下单的优惠券，都放在一个页面里给你选。</p>

          <div class="home-banner__search">
            <el-input v-model="searchForm.keyword" size="large" placeholder="搜索店名、地址或想吃的类型" @keyup.enter="goToShops()">
              <template #prefix>
                <el-icon><Search /></el-icon>
              </template>
            </el-input>
            <el-select v-model="searchForm.city" size="large" clearable placeholder="选择城市">
              <el-option v-for="city in CITY_OPTIONS" :key="city" :label="city" :value="city" />
            </el-select>
            <el-button type="primary" size="large" round @click="goToShops()">去找店</el-button>
          </div>

          <div class="home-banner__cats">
            <button
              v-for="category in quickCategories"
              :key="category.id"
              type="button"
              class="home-banner__cat"
              @click="openCategory(category)"
            >
              {{ category.name }}
            </button>
          </div>
        </div>

        <router-link v-if="bannerShop" :to="`/shops/${bannerShop.id}`" class="home-banner__side">
          <img :src="getCoverImage(bannerShop.coverImage || bannerShop.mediaList?.[0]?.url)" :alt="bannerShop.name" />
          <div class="home-banner__side-copy">
            <span>{{ bannerShop.city || '附近推荐' }}</span>
            <strong>{{ bannerShop.name }}</strong>
            <p>{{ bannerShop.description || '先看这家店，通常不会让第一次打开首页的人失望。' }}</p>
            <div class="home-banner__side-meta">
              <span>{{ bannerShop.avgScore || 0 }} 分</span>
              <span>{{ formatNumber(bannerShop.commentCount) }} 条评价</span>
              <span>{{ formatNumber(bannerShop.favoriteCount) }} 人收藏</span>
            </div>
          </div>
        </router-link>
      </div>
    </section>

    <section class="container page-block">
      <div class="home-page__head">
        <div>
          <h2 class="section-title">热门推荐</h2>
          <p class="section-copy">先看大家最近更愿意去、评分也更稳的店。</p>
        </div>
        <router-link class="home-page__more" to="/shops">更多店铺</router-link>
      </div>

      <el-skeleton :rows="6" animated :loading="loading">
        <div class="home-page__shop-grid">
          <ShopCard v-for="shop in recommendationShops" :key="shop.id" :shop="shop" />
        </div>
      </el-skeleton>
    </section>

    <section class="container page-block">
      <div class="home-page__head">
        <div>
          <h2 class="section-title">超值优惠</h2>
          <p class="section-copy">适合现在就下单的券，价格直接摆给你看。</p>
        </div>
      </div>

      <div class="home-page__coupon-grid">
        <CouponCard v-for="coupon in featuredCoupons" :key="coupon.id" :coupon="coupon" compact />
      </div>
    </section>

    <section class="container page-block">
      <div class="home-page__head">
        <div>
          <h2 class="section-title">最新评价</h2>
          <p class="section-copy">店值不值得去，最近留下来的真实评价最有参考价值。</p>
        </div>
      </div>

      <div class="home-page__comment-grid">
        <router-link
          v-for="comment in latestComments"
          :key="comment.id"
          :to="`/shops/${comment.shopId}`"
          class="home-page__comment surface hover-float"
        >
          <strong>{{ comment.shopVO?.name || '店铺' }}</strong>
          <p>{{ comment.content }}</p>
          <span>{{ comment.userVO?.userName || '用户' }} · {{ formatDateTime(comment.createTime, 'MM-DD HH:mm') }}</span>
        </router-link>
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.home-banner {
  padding: 20px 0 10px;
}

.home-banner__inner {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 380px;
  gap: 20px;
}

.home-banner__main,
.home-banner__side {
  overflow: hidden;
  border-radius: 20px;
  background: #fff;
  border: 1px solid rgba(255, 180, 0, 0.2);
  box-shadow: 0 18px 40px rgba(34, 25, 12, 0.06);
}

.home-banner__main {
  padding: 30px;
  background:
    radial-gradient(circle at top left, rgba(255, 225, 137, 0.48), transparent 26%),
    linear-gradient(180deg, #fffdf8 0%, #fff7e9 100%);
}

.home-banner__main h1 {
  margin: 0;
  color: var(--color-title);
  font-size: clamp(34px, 5vw, 54px);
  line-height: 1.18;
}

.home-banner__main p {
  margin: 14px 0 0;
  max-width: 640px;
  color: var(--color-body);
  font-size: 16px;
  line-height: 1.85;
}

.home-banner__search {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 140px auto;
  gap: 12px;
  margin-top: 24px;
}

.home-banner__cats {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  margin-top: 24px;
}

.home-banner__cat {
  padding: 14px 12px;
  border: 0;
  border-radius: 14px;
  background: #fff;
  color: #6a5432;
  font: inherit;
  font-weight: 600;
  box-shadow: inset 0 0 0 1px rgba(255, 180, 0, 0.18);
  cursor: pointer;
}

.home-banner__side {
  display: grid;
  text-decoration: none;
  color: inherit;
}

.home-banner__side img {
  width: 100%;
  height: 230px;
  object-fit: cover;
}

.home-banner__side-copy {
  padding: 20px;
}

.home-banner__side-copy > span {
  color: #ff7a00;
  font-size: 13px;
  font-weight: 700;
}

.home-banner__side-copy strong {
  display: block;
  margin-top: 10px;
  color: var(--color-title);
  font-size: 28px;
}

.home-banner__side-copy p {
  margin: 10px 0 0;
  color: var(--color-body);
  line-height: 1.75;
}

.home-banner__side-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin-top: 14px;
  color: #8b5a00;
  font-size: 13px;
}

.home-page__head {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-end;
}

.home-page__more {
  color: #ff7a00;
  text-decoration: none;
  font-weight: 700;
}

.home-page__shop-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 18px;
  margin-top: 22px;
}

.home-page__coupon-grid {
  display: grid;
  gap: 16px;
  margin-top: 22px;
}

.home-page__comment-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
  margin-top: 22px;
}

.home-page__comment {
  display: grid;
  gap: 10px;
  padding: 20px;
  text-decoration: none;
}

.home-page__comment strong {
  color: var(--color-title);
  font-size: 18px;
}

.home-page__comment p {
  margin: 0;
  color: var(--color-body);
  line-height: 1.78;
  min-height: 76px;
}

.home-page__comment span {
  color: var(--color-muted);
  font-size: 13px;
}

@media (max-width: 1180px) {
  .home-banner__inner {
    grid-template-columns: 1fr;
  }

  .home-page__shop-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .home-banner__search,
  .home-banner__cats,
  .home-page__shop-grid,
  .home-page__comment-grid {
    grid-template-columns: 1fr;
  }

  .home-page__head {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
