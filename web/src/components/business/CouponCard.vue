<script setup lang="ts">
import { Timer } from '@element-plus/icons-vue';
import type { CouponVO } from '@/types/models';
import { COUPON_TYPE_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime, resolveOption } from '@/utils/format';

defineProps<{
  coupon: CouponVO;
  compact?: boolean;
}>();

defineEmits<{
  buy: [coupon: CouponVO];
}>();
</script>

<template>
  <div class="coupon-card hover-float" :class="{ 'coupon-card--compact': compact }">
    <div class="coupon-card__left">
      <span class="coupon-card__type">{{ resolveOption(COUPON_TYPE_OPTIONS, coupon.type).label }}</span>
      <strong>{{ formatCurrency(coupon.discountPrice) }}</strong>
      <small>门市价 {{ formatCurrency(coupon.price) }}</small>
    </div>

    <div class="coupon-card__right">
      <div class="coupon-card__top">
        <div>
          <h3>{{ coupon.title }}</h3>
          <p>{{ coupon.description || '先领券，再决定要不要去。' }}</p>
        </div>
        <span class="coupon-card__stock">剩余 {{ coupon.stock ?? 0 }}</span>
      </div>

      <div class="coupon-card__bottom">
        <div class="coupon-card__time">
          <el-icon><Timer /></el-icon>
          <span>领取截止 {{ formatDateTime(coupon.availableEndTime, 'YYYY-MM-DD') }}</span>
        </div>
        <el-button type="primary" round @click="$emit('buy', coupon)">
          {{ coupon.type === 2 ? '马上抢' : '立即购买' }}
        </el-button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.coupon-card {
  display: grid;
  grid-template-columns: 180px minmax(0, 1fr);
  overflow: hidden;
  border-radius: 18px;
  border: 1px solid rgba(255, 180, 0, 0.22);
  background: #fff;
  box-shadow: 0 16px 38px rgba(34, 25, 12, 0.06);
}

.coupon-card__left {
  display: grid;
  align-content: center;
  gap: 10px;
  padding: 24px 18px;
  background: linear-gradient(180deg, #fff8df, #fff1c8);
  text-align: center;
}

.coupon-card__type {
  color: #8b5a00;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.coupon-card__left strong {
  color: #ff7a00;
  font-family: var(--font-display);
  font-size: 34px;
  line-height: 1;
}

.coupon-card__left small {
  color: #9b7b52;
}

.coupon-card__right {
  padding: 20px;
}

.coupon-card__top,
.coupon-card__bottom {
  display: flex;
  justify-content: space-between;
  gap: 16px;
}

.coupon-card__top h3 {
  margin: 0;
  color: var(--color-title);
  font-size: 22px;
}

.coupon-card__top p {
  margin: 10px 0 0;
  color: var(--color-body);
  line-height: 1.72;
}

.coupon-card__stock {
  flex: 0 0 auto;
  color: #8b5a00;
  font-size: 13px;
}

.coupon-card__bottom {
  align-items: center;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px dashed rgba(255, 180, 0, 0.34);
}

.coupon-card__time {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--color-body);
  font-size: 13px;
}

.coupon-card--compact {
  grid-template-columns: 140px minmax(0, 1fr);
}

.coupon-card--compact .coupon-card__left {
  padding: 18px 12px;
}

.coupon-card--compact .coupon-card__left strong {
  font-size: 28px;
}

.coupon-card--compact .coupon-card__top h3 {
  font-size: 20px;
}

@media (max-width: 768px) {
  .coupon-card {
    grid-template-columns: 1fr;
  }

  .coupon-card__bottom,
  .coupon-card__top {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
