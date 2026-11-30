<script setup lang="ts">
import { Location, StarFilled } from '@element-plus/icons-vue';
import type { ShopVO } from '@/types/models';
import { formatNumber, getCoverImage } from '@/utils/format';

defineProps<{
  shop: ShopVO;
}>();
</script>

<template>
  <router-link :to="{ name: 'shop-detail', params: { id: shop.id } }" class="h5-shop-card h5-card">
    <img class="h5-shop-card__cover" :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
    <div class="h5-shop-card__body">
      <div class="h5-shop-card__meta">
        <span class="h5-shop-card__city">{{ shop.city || '附近推荐' }}</span>
        <span class="h5-shop-card__rating">
          <el-icon><StarFilled /></el-icon>
          {{ shop.avgScore || '4.8' }}
        </span>
      </div>
      <strong class="h5-shop-card__title">{{ shop.name || '店铺' }}</strong>
      <p class="h5-shop-card__desc">{{ shop.description || '点击查看店铺简介、优惠和用户评价。' }}</p>
      <div class="h5-shop-card__footer">
        <span class="h5-shop-card__address">
          <el-icon><Location /></el-icon>
          {{ shop.address || '查看店铺详情' }}
        </span>
        <span>{{ formatNumber(shop.favoriteCount) }} 收藏</span>
      </div>
    </div>
  </router-link>
</template>

<style scoped lang="scss">
.h5-shop-card {
  display: grid;
  overflow: hidden;
  grid-template-rows: 220px auto;
  text-decoration: none;
  transition: transform 180ms ease, box-shadow 180ms ease;
}

.h5-shop-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 26px 58px rgba(25, 34, 49, 0.16);
}

.h5-shop-card__cover {
  width: 100%;
  height: 220px;
  object-fit: cover;
}

.h5-shop-card__body {
  display: grid;
  gap: 12px;
  padding: 18px;
}

.h5-shop-card__meta,
.h5-shop-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: var(--h5-text-muted);
  font-size: 12px;
}

.h5-shop-card__city {
  display: inline-flex;
  align-items: center;
  padding: 5px 10px;
  border-radius: 999px;
  background: rgba(47, 118, 255, 0.1);
  color: var(--h5-accent);
  font-weight: 700;
}

.h5-shop-card__rating,
.h5-shop-card__address {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.h5-shop-card__rating {
  color: #ff8a00;
  font-weight: 700;
}

.h5-shop-card__title {
  color: var(--h5-text);
  font-size: 20px;
  font-weight: 800;
}

.h5-shop-card__desc {
  margin: 0;
  color: var(--h5-text-soft);
  font-size: 14px;
  line-height: 1.7;
}

@media (max-width: 640px) {
  .h5-shop-card {
    grid-template-rows: 180px auto;
  }

  .h5-shop-card__cover {
    height: 180px;
  }
}
</style>
