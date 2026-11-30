<script setup lang="ts">
import { Location, StarFilled } from '@element-plus/icons-vue';
import type { ShopVO } from '@/types/models';
import { formatNumber, getCoverImage } from '@/utils/format';

defineProps<{
  shop: ShopVO;
  compact?: boolean;
}>();
</script>

<template>
  <router-link :to="{ name: 'wx-shop-detail', params: { id: shop.id } }" class="wx-shop-card wx-card">
    <img class="wx-shop-card__cover" :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
    <div class="wx-shop-card__body">
      <div class="wx-shop-card__meta">
        <span class="wx-shop-card__city">{{ shop.city || '附近推荐' }}</span>
        <span class="wx-shop-card__rating">
          <el-icon><StarFilled /></el-icon>
          {{ shop.avgScore || '4.8' }}
        </span>
      </div>
      <strong class="wx-shop-card__title">{{ shop.name || '店铺' }}</strong>
      <p v-if="shop.description" class="wx-shop-card__desc">
        {{ shop.description }}
      </p>
      <div class="wx-shop-card__footer">
        <span class="wx-shop-card__address">
          <el-icon><Location /></el-icon>
          {{ shop.address || '查看店铺详情' }}
        </span>
        <span>{{ formatNumber(shop.favoriteCount) }} 收藏</span>
      </div>
    </div>
  </router-link>
</template>

<style scoped lang="scss">
.wx-shop-card {
  display: grid;
  grid-template-columns: 112px minmax(0, 1fr);
  gap: 12px;
  padding: 10px;
  text-decoration: none;
  color: inherit;
}

.wx-shop-card__cover {
  width: 112px;
  height: 112px;
  border-radius: 18px;
  object-fit: cover;
}

.wx-shop-card__body {
  display: grid;
  gap: 8px;
  align-content: start;
  min-width: 0;
}

.wx-shop-card__meta,
.wx-shop-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  color: var(--wx-text-muted);
  font-size: 12px;
}

.wx-shop-card__city {
  display: inline-flex;
  padding: 4px 8px;
  border-radius: 999px;
  background: rgba(53, 120, 255, 0.1);
  color: var(--wx-accent);
  font-weight: 700;
}

.wx-shop-card__rating,
.wx-shop-card__address {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.wx-shop-card__rating {
  color: #ff8a00;
  font-weight: 700;
}

.wx-shop-card__title {
  overflow: hidden;
  color: var(--wx-text);
  font-size: 17px;
  font-weight: 800;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wx-shop-card__desc {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  color: var(--wx-text-soft);
  font-size: 13px;
  line-height: 1.6;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.wx-shop-card__footer {
  margin-top: auto;
}
</style>
