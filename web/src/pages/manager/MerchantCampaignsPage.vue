<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useMerchantConsole } from '@/composables/useMerchantConsole';
import { COUPON_STATUS_OPTIONS, COUPON_TYPE_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime } from '@/utils/format';

const { shops, selectedShop, coupons, refreshAll, selectShop } = useMerchantConsole();

onMounted(refreshAll);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Campaigns</div>
      <h1 class="dashboard-hero__title">活动与券</h1>
      <p class="dashboard-hero__copy">查看门店对外展示的优惠活动、价格和库存，方便你核对当前上架内容。</p>
    </section>

    <section class="merchant-campaigns__switch">
      <button
        v-for="shop in shops"
        :key="shop.id"
        type="button"
        class="surface merchant-campaigns__chip"
        :class="{ 'is-active': selectedShop?.id === shop.id }"
        @click="selectShop(shop.id)"
      >
        {{ shop.name }}
      </button>
    </section>

    <section class="merchant-campaigns__grid">
      <article v-for="coupon in coupons" :key="coupon.id" class="surface dashboard-panel">
        <div class="merchant-campaigns__head">
          <div>
            <div class="merchant-campaigns__meta">
              <StatusTag :value="coupon.type" :options="COUPON_TYPE_OPTIONS" />
              <StatusTag :value="coupon.status" :options="COUPON_STATUS_OPTIONS" />
            </div>
            <h3>{{ coupon.title }}</h3>
            <p>{{ coupon.description || '活动文案待补充' }}</p>
          </div>
          <div class="merchant-campaigns__price">
            <strong>{{ formatCurrency(coupon.discountPrice) }}</strong>
            <span>原价 {{ formatCurrency(coupon.price) }}</span>
          </div>
        </div>

        <div class="dashboard-meta">
          <span>库存 {{ coupon.stock || 0 }}</span>
          <span>可领 {{ formatDateTime(coupon.availableStartTime, 'MM-DD') }} 至 {{ formatDateTime(coupon.availableEndTime, 'MM-DD') }}</span>
          <span>可用 {{ formatDateTime(coupon.useStartTime, 'MM-DD') }} 至 {{ formatDateTime(coupon.useEndTime, 'MM-DD') }}</span>
        </div>
      </article>
    </section>

    <el-empty v-if="!coupons.length" description="当前门店还没有活动" />
  </div>
</template>

<style scoped lang="scss">
.merchant-campaigns__switch {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.merchant-campaigns__chip {
  padding: 12px 18px;
  border: 1px solid var(--color-line);
  cursor: pointer;
  font-weight: 600;
}

.merchant-campaigns__chip.is-active,
.merchant-campaigns__chip:hover {
  border-color: rgba(217, 101, 51, 0.34);
}

.merchant-campaigns__grid {
  display: grid;
  gap: 18px;
}

.merchant-campaigns__head,
.merchant-campaigns__price {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
}

.merchant-campaigns__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.merchant-campaigns__head h3 {
  margin: 14px 0 0;
  color: var(--color-title);
  font-size: 28px;
}

.merchant-campaigns__head p {
  margin: 12px 0 0;
  color: var(--color-body);
  line-height: 1.76;
}

.merchant-campaigns__price {
  flex-direction: column;
  align-items: flex-end;
}

.merchant-campaigns__price strong {
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 32px;
}

.merchant-campaigns__price span {
  color: var(--color-muted);
  font-size: 13px;
}
</style>
