<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useMerchantConsole } from '@/composables/useMerchantConsole';
import { SHOP_AUDIT_STATUS_OPTIONS, SHOP_BUSINESS_STATUS_OPTIONS } from '@/utils/constants';
import { formatNumber, getCoverImage } from '@/utils/format';

const { shops, selectedShop, coupons, refreshAll, selectShop } = useMerchantConsole();

onMounted(refreshAll);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Shops</div>
      <h1 class="dashboard-hero__title">门店总览</h1>
      <p class="dashboard-hero__copy">先选中要看的门店，再集中查看门店状态、基础信息和活动情况。</p>
    </section>

    <section class="merchant-shops__grid">
      <button
        v-for="shop in shops"
        :key="shop.id"
        type="button"
        class="surface merchant-shops__card"
        :class="{ 'is-active': selectedShop?.id === shop.id }"
        @click="selectShop(shop.id)"
      >
        <img :src="getCoverImage(shop.coverImage || shop.mediaList?.[0]?.url)" :alt="shop.name" />
        <div class="merchant-shops__copy">
          <div class="merchant-shops__head">
            <strong>{{ shop.name }}</strong>
            <span>{{ shop.city || '城市待补充' }}</span>
          </div>
          <div class="dashboard-meta">
            <span>评分 {{ shop.avgScore || 0 }}</span>
            <span>评论 {{ formatNumber(shop.commentCount) }}</span>
            <span>收藏 {{ formatNumber(shop.favoriteCount) }}</span>
          </div>
        </div>
      </button>
    </section>

    <section v-if="selectedShop" class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Overview</div>
            <h3>{{ selectedShop.name }}</h3>
          </div>
        </div>

        <div class="dashboard-meta">
          <span>{{ selectedShop.city || '城市待补充' }}</span>
          <span>{{ selectedShop.address || '地址待补充' }}</span>
          <StatusTag :value="selectedShop.businessStatus" :options="SHOP_BUSINESS_STATUS_OPTIONS" />
          <StatusTag :value="selectedShop.auditStatus" :options="SHOP_AUDIT_STATUS_OPTIONS" />
        </div>

        <p class="merchant-shops__description">{{ selectedShop.description || '这家店还没有补充简介。' }}</p>

        <div class="merchant-shops__data-grid">
          <div class="soft-card merchant-shops__metric">
            <span>浏览热度</span>
            <strong>{{ formatNumber(selectedShop.viewCount) }}</strong>
          </div>
          <div class="soft-card merchant-shops__metric">
            <span>收藏人数</span>
            <strong>{{ formatNumber(selectedShop.favoriteCount) }}</strong>
          </div>
          <div class="soft-card merchant-shops__metric">
            <span>评论数量</span>
            <strong>{{ formatNumber(selectedShop.commentCount) }}</strong>
          </div>
          <div class="soft-card merchant-shops__metric">
            <span>活动数量</span>
            <strong>{{ formatNumber(coupons.length) }}</strong>
          </div>
        </div>
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Campaigns</div>
            <h3>当前活动</h3>
          </div>
          <router-link to="/dashboard/merchant/campaigns">
            <el-button text>全部活动</el-button>
          </router-link>
        </div>

        <div v-if="coupons.length" class="merchant-shops__campaign-list">
          <article v-for="coupon in coupons.slice(0, 5)" :key="coupon.id" class="soft-card merchant-shops__campaign">
            <div>
              <strong>{{ coupon.title }}</strong>
              <p>{{ coupon.description || '活动文案待补充' }}</p>
            </div>
            <span>{{ coupon.stock || 0 }} 份</span>
          </article>
        </div>

        <el-empty v-else description="当前门店还没有活动" />
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.merchant-shops__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}

.merchant-shops__card {
  overflow: hidden;
  padding: 0;
  border: 1px solid var(--color-line);
  cursor: pointer;
  transition:
    transform 0.22s ease,
    box-shadow 0.22s ease,
    border-color 0.22s ease;
}

.merchant-shops__card.is-active,
.merchant-shops__card:hover {
  transform: translateY(-2px);
  box-shadow: var(--shadow-soft);
  border-color: rgba(217, 101, 51, 0.34);
}

.merchant-shops__card img {
  width: 100%;
  height: 220px;
  object-fit: cover;
}

.merchant-shops__copy {
  padding: 18px;
}

.merchant-shops__head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.merchant-shops__head strong {
  color: var(--color-title);
  font-size: 20px;
}

.merchant-shops__head span {
  color: var(--color-body);
  font-size: 13px;
}

.merchant-shops__description {
  margin: 18px 0 0;
  color: var(--color-body);
  line-height: 1.82;
}

.merchant-shops__data-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  margin-top: 20px;
}

.merchant-shops__metric,
.merchant-shops__campaign {
  padding: 18px;
}

.merchant-shops__metric span {
  color: var(--color-muted);
  font-size: 12px;
}

.merchant-shops__metric strong {
  display: block;
  margin-top: 8px;
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 30px;
}

.merchant-shops__campaign-list {
  display: grid;
  gap: 14px;
}

.merchant-shops__campaign {
  display: flex;
  justify-content: space-between;
  gap: 14px;
}

.merchant-shops__campaign strong {
  color: var(--color-title);
}

.merchant-shops__campaign p,
.merchant-shops__campaign span {
  margin: 8px 0 0;
  color: var(--color-body);
}

@media (max-width: 1120px) {
  .merchant-shops__grid {
    grid-template-columns: 1fr;
  }
}
</style>
