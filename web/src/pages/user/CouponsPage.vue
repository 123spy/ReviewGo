<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useUserWorkspace } from '@/composables/useUserWorkspace';
import { USER_COUPON_STATUS_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime } from '@/utils/format';

const { couponsLoading, userCoupons, loadUserCoupons } = useUserWorkspace();
const activeFilter = ref<'all' | 'available' | 'used' | 'expired'>('all');

const filteredCoupons = computed(() => {
  if (activeFilter.value === 'available') {
    return userCoupons.value.filter((item) => item.status === 0);
  }
  if (activeFilter.value === 'used') {
    return userCoupons.value.filter((item) => item.status === 1);
  }
  if (activeFilter.value === 'expired') {
    return userCoupons.value.filter((item) => item.status === 2 || item.status === 3);
  }
  return userCoupons.value;
});

onMounted(loadUserCoupons);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero dashboard-hero--split">
      <div>
        <div class="section-eyebrow">Wallet</div>
        <h1 class="dashboard-hero__title">我的券包</h1>
        <p class="dashboard-hero__copy">所有已领取的优惠券都集中在这里，准备下单时可以直接使用。</p>
      </div>

      <div class="coupon-page__hero-card soft-card">
        <span>当前筛选</span>
        <strong>{{ activeFilter === 'all' ? '全部优惠券' : activeFilter === 'available' ? '可使用' : activeFilter === 'used' ? '已使用' : '已过期 / 已退款' }}</strong>
      </div>
    </section>

    <section class="surface dashboard-panel">
      <div class="coupon-page__filters">
        <button :class="{ 'is-active': activeFilter === 'all' }" @click="activeFilter = 'all'">全部</button>
        <button :class="{ 'is-active': activeFilter === 'available' }" @click="activeFilter = 'available'">可使用</button>
        <button :class="{ 'is-active': activeFilter === 'used' }" @click="activeFilter = 'used'">已使用</button>
        <button :class="{ 'is-active': activeFilter === 'expired' }" @click="activeFilter = 'expired'">已过期</button>
      </div>

      <div v-if="filteredCoupons.length" v-loading="couponsLoading" class="coupon-page__grid">
        <article v-for="row in filteredCoupons" :key="row.id" class="coupon-page__card soft-card">
          <div class="coupon-page__card-top">
            <div>
              <span class="coupon-page__code">券码 {{ row.code }}</span>
              <h3>{{ row.couponVO?.title }}</h3>
            </div>
            <StatusTag :value="row.status" :options="USER_COUPON_STATUS_OPTIONS" />
          </div>
          <p>{{ row.shopVO?.name }}</p>
          <div class="coupon-page__price">
            <strong>{{ formatCurrency(row.couponVO?.discountPrice) }}</strong>
            <span>原价 {{ formatCurrency(row.couponVO?.price) }}</span>
          </div>
          <div class="dashboard-meta">
            <span>领取 {{ formatDateTime(row.obtainTime) }}</span>
            <span>到期 {{ formatDateTime(row.expireTime) }}</span>
          </div>
        </article>
      </div>

      <el-empty v-else description="当前筛选下没有优惠券" />
    </section>
  </div>
</template>

<style scoped lang="scss">
.coupon-page__hero-card {
  display: grid;
  align-content: center;
  gap: 10px;
  padding: 24px;
}

.coupon-page__hero-card span {
  color: var(--color-muted);
  font-size: 12px;
}

.coupon-page__hero-card strong {
  color: var(--color-title);
  font-size: 28px;
  line-height: 1.2;
}

.coupon-page__filters {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 20px;
}

.coupon-page__filters button {
  padding: 10px 16px;
  border: 0;
  border-radius: 999px;
  color: var(--color-body);
  background: rgba(248, 243, 238, 0.96);
  font-weight: 600;
  cursor: pointer;
}

.coupon-page__filters button.is-active {
  color: #fff;
  background: linear-gradient(135deg, #2e90ff, #ff8a48);
}

.coupon-page__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.coupon-page__card {
  padding: 20px;
}

.coupon-page__card-top,
.coupon-page__price {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: flex-start;
}

.coupon-page__code {
  color: var(--color-muted);
  font-size: 12px;
}

.coupon-page__card h3 {
  margin: 8px 0 0;
  color: var(--color-title);
  font-size: 24px;
}

.coupon-page__card p {
  margin: 12px 0 0;
  color: var(--color-body);
}

.coupon-page__price {
  margin-top: 18px;
}

.coupon-page__price strong {
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 28px;
}

.coupon-page__price span {
  color: var(--color-muted);
  font-size: 13px;
}

@media (max-width: 960px) {
  .coupon-page__grid {
    grid-template-columns: 1fr;
  }
}
</style>
