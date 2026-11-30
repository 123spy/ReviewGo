<script setup lang="ts">
import { onMounted } from 'vue';
import { Delete } from '@element-plus/icons-vue';
import { useUserWorkspace } from '@/composables/useUserWorkspace';
import { formatNumber, getCoverImage } from '@/utils/format';

const { favoritesLoading, favorites, favoriteSpotlight, loadFavorites, handleRemoveFavorite } = useUserWorkspace();

onMounted(loadFavorites);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Favorites</div>
      <h1 class="dashboard-hero__title">我的收藏</h1>
      <p class="dashboard-hero__copy">把喜欢的店留在自己的主页里，想去的时候不用重新翻找。</p>
    </section>

    <section v-if="favoriteSpotlight" class="surface dashboard-panel favorite-page__spotlight">
      <img
        :src="getCoverImage(favoriteSpotlight.shopVO?.coverImage || favoriteSpotlight.shopVO?.mediaList?.[0]?.url)"
        :alt="favoriteSpotlight.shopVO?.name"
      />
      <div>
        <span>{{ favoriteSpotlight.shopVO?.city || '附近' }}</span>
        <h3>{{ favoriteSpotlight.shopVO?.name }}</h3>
        <p>{{ favoriteSpotlight.shopVO?.description || '这家店已经是你收藏夹里最靠前的一家。' }}</p>
        <div class="dashboard-meta">
          <span>{{ favoriteSpotlight.shopVO?.avgScore || 0 }} 分</span>
          <span>{{ formatNumber(favoriteSpotlight.shopVO?.commentCount) }} 条评论</span>
          <span>{{ formatNumber(favoriteSpotlight.shopVO?.favoriteCount) }} 人收藏</span>
        </div>
        <div class="dashboard-hero__actions">
          <router-link :to="`/shops/${favoriteSpotlight.shopId}`">
            <el-button type="primary" round>打开店铺</el-button>
          </router-link>
          <el-button round plain @click="handleRemoveFavorite(favoriteSpotlight)">取消收藏</el-button>
        </div>
      </div>
    </section>

    <section class="favorite-page__grid" v-loading="favoritesLoading">
      <article v-for="row in favorites" :key="row.id" class="surface favorite-page__card">
        <img :src="getCoverImage(row.shopVO?.coverImage || row.shopVO?.mediaList?.[0]?.url)" :alt="row.shopVO?.name" />
        <div class="favorite-page__card-copy">
          <div class="favorite-page__card-head">
            <strong>{{ row.shopVO?.name }}</strong>
            <span>{{ row.shopVO?.avgScore || 0 }} 分</span>
          </div>
          <p>{{ row.shopVO?.city || '附近' }} · {{ row.shopVO?.address || '地址待补充' }}</p>
          <div class="dashboard-meta">
            <span>{{ formatNumber(row.shopVO?.commentCount) }} 条评论</span>
            <span>{{ formatNumber(row.shopVO?.favoriteCount) }} 人收藏</span>
          </div>
          <div class="favorite-page__actions">
            <router-link :to="`/shops/${row.shopId}`">
              <el-button text>查看详情</el-button>
            </router-link>
            <el-button text type="danger" @click="handleRemoveFavorite(row)">
              <el-icon><Delete /></el-icon>
              取消收藏
            </el-button>
          </div>
        </div>
      </article>
    </section>

    <el-empty v-if="!favorites.length && !favoritesLoading" description="你还没有收藏任何店铺" />
  </div>
</template>

<style scoped lang="scss">
.favorite-page__spotlight {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  gap: 24px;
}

.favorite-page__spotlight img,
.favorite-page__card img {
  width: 100%;
  border-radius: 24px;
  object-fit: cover;
}

.favorite-page__spotlight img {
  height: 280px;
}

.favorite-page__spotlight span {
  color: #2e90ff;
  font-size: 13px;
  font-weight: 700;
}

.favorite-page__spotlight h3 {
  margin: 16px 0 0;
  color: var(--color-title);
  font-size: 34px;
}

.favorite-page__spotlight p {
  margin: 14px 0 0;
  color: var(--color-body);
  line-height: 1.82;
}

.favorite-page__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.favorite-page__card {
  overflow: hidden;
}

.favorite-page__card img {
  height: 210px;
}

.favorite-page__card-copy {
  padding: 20px;
}

.favorite-page__card-head,
.favorite-page__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.favorite-page__card-head strong {
  color: var(--color-title);
  font-size: 20px;
}

.favorite-page__card-head span {
  color: #2e90ff;
  font-weight: 700;
}

.favorite-page__card-copy p {
  margin: 12px 0 0;
  color: var(--color-body);
  line-height: 1.74;
}

.favorite-page__actions {
  margin-top: 16px;
}

@media (max-width: 1180px) {
  .favorite-page__spotlight,
  .favorite-page__grid {
    grid-template-columns: 1fr;
  }
}
</style>
