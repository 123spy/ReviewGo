<script setup lang="ts">
import { Location, StarFilled } from '@element-plus/icons-vue';
import type { ShopVO } from '@/types/models';
import { formatNumber, getCoverImage } from '@/utils/format';

defineProps<{
  shop: ShopVO;
}>();
</script>

<template>
  <router-link class="shop-card hover-float" :to="`/shops/${shop.id}`">
    <div class="shop-card__cover">
      <img :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
      <span class="shop-card__city">{{ shop.city || '附近' }}</span>
    </div>

    <div class="shop-card__body">
      <div class="shop-card__title">
        <h3>{{ shop.name }}</h3>
        <span v-if="shop.businessStatus === 1" class="shop-card__status">营业中</span>
      </div>

      <div class="shop-card__score">
        <el-icon><StarFilled /></el-icon>
        <strong>{{ shop.avgScore || 0 }}</strong>
        <span>{{ formatNumber(shop.commentCount) }} 条评价</span>
        <span>{{ formatNumber(shop.favoriteCount) }} 人收藏</span>
      </div>

      <p class="shop-card__desc">{{ shop.description || '先看看这家店的评价和优惠，再决定要不要去。' }}</p>

      <div v-if="shop.tags?.length" class="shop-card__tags">
        <span v-for="tag in shop.tags.slice(0, 4)" :key="tag">{{ tag }}</span>
      </div>

      <div class="shop-card__foot">
        <span class="shop-card__address">
          <el-icon><Location /></el-icon>
          {{ shop.address || '地址待补充' }}
        </span>
        <span class="shop-card__link">查看详情</span>
      </div>
    </div>
  </router-link>
</template>

<style scoped lang="scss">
.shop-card {
  display: block;
  overflow: hidden;
  border-radius: 18px;
  background: #fff;
  border: 1px solid rgba(229, 199, 132, 0.28);
  color: inherit;
  text-decoration: none;
  box-shadow: 0 16px 38px rgba(34, 25, 12, 0.06);
}

.shop-card__cover {
  position: relative;
  aspect-ratio: 16 / 10;
  overflow: hidden;
}

.shop-card__cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.35s ease;
}

.shop-card:hover .shop-card__cover img {
  transform: scale(1.04);
}

.shop-card__city {
  position: absolute;
  left: 14px;
  top: 14px;
  padding: 6px 10px;
  border-radius: 999px;
  background: rgba(17, 16, 22, 0.58);
  color: #fff;
  font-size: 12px;
}

.shop-card__body {
  padding: 18px;
}

.shop-card__title {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.shop-card__title h3 {
  margin: 0;
  color: var(--color-title);
  font-size: 22px;
  line-height: 1.3;
}

.shop-card__status {
  flex: 0 0 auto;
  padding: 5px 10px;
  border-radius: 999px;
  background: #e9fff1;
  color: #18a058;
  font-size: 12px;
  font-weight: 600;
}

.shop-card__score {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 12px;
  align-items: center;
  margin-top: 12px;
  color: #8b5a00;
  font-size: 13px;
}

.shop-card__score strong {
  color: #ff7a00;
  font-size: 18px;
}

.shop-card__desc {
  margin: 12px 0 0;
  color: var(--color-body);
  line-height: 1.75;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.shop-card__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 14px;
}

.shop-card__tags span {
  padding: 6px 10px;
  border-radius: 999px;
  background: #fff6e8;
  color: #8b5a00;
  font-size: 12px;
}

.shop-card__foot {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid rgba(229, 199, 132, 0.22);
}

.shop-card__address,
.shop-card__link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}

.shop-card__address {
  color: var(--color-body);
}

.shop-card__link {
  color: #ff7a00;
  font-weight: 700;
}
</style>
