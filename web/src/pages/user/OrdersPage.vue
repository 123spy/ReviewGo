<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import { CreditCard } from '@element-plus/icons-vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useUserWorkspace } from '@/composables/useUserWorkspace';
import { ORDER_STATUS_OPTIONS, PAY_TYPE_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime } from '@/utils/format';

const {
  ordersLoading,
  orders,
  payDialogVisible,
  payType,
  loadOrders,
  loadUserCoupons,
  openPayDialog,
  handlePay,
  handleCancelOrder,
} = useUserWorkspace();

const activeFilter = ref<'all' | 'pending' | 'finished'>('all');

const filteredOrders = computed(() => {
  if (activeFilter.value === 'pending') {
    return orders.value.filter((item) => item.status === 0);
  }
  if (activeFilter.value === 'finished') {
    return orders.value.filter((item) => item.status === 1 || item.status === 3 || item.status === 4);
  }
  return orders.value;
});

onMounted(async () => {
  await Promise.all([loadOrders(), loadUserCoupons()]);
});
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Orders</div>
      <h1 class="dashboard-hero__title">我的订单</h1>
      <p class="dashboard-hero__copy">待支付、已完成和已取消的订单都会保留在这里，方便随时回看。</p>
      <div class="dashboard-hero__actions">
        <el-button round :type="activeFilter === 'all' ? 'primary' : 'default'" @click="activeFilter = 'all'">全部订单</el-button>
        <el-button round :type="activeFilter === 'pending' ? 'primary' : 'default'" @click="activeFilter = 'pending'">待支付</el-button>
        <el-button round :type="activeFilter === 'finished' ? 'primary' : 'default'" @click="activeFilter = 'finished'">已完成</el-button>
      </div>
    </section>

    <section class="dashboard-stack" v-loading="ordersLoading">
      <article v-for="row in filteredOrders" :key="row.id" class="surface dashboard-panel">
        <div class="order-page__head">
          <div>
            <span class="order-page__no">{{ row.orderNo }}</span>
            <h3>{{ row.couponVO?.title }}</h3>
            <p>{{ row.shopVO?.name }}</p>
          </div>
          <StatusTag :value="row.status" :options="ORDER_STATUS_OPTIONS" />
        </div>

        <div class="dashboard-meta">
          <span>下单 {{ formatDateTime(row.createTime) }}</span>
          <span>支付 {{ formatDateTime(row.payTime) }}</span>
          <span>订单金额 {{ formatCurrency(row.payAmount || row.totalAmount) }}</span>
        </div>

        <div class="order-page__actions">
          <router-link :to="`/shops/${row.shopId}`">
            <el-button text>回到店铺</el-button>
          </router-link>
          <el-button v-if="row.status === 0" text type="primary" @click="openPayDialog(row)">
            <el-icon><CreditCard /></el-icon>
            去支付
          </el-button>
          <el-button v-if="row.status === 0 || row.status === 1" text type="danger" @click="handleCancelOrder(row)">
            取消订单
          </el-button>
        </div>
      </article>
    </section>

    <el-empty v-if="!filteredOrders.length && !ordersLoading" description="当前筛选下没有订单" />

    <el-dialog v-model="payDialogVisible" title="订单支付" width="420px">
      <el-radio-group v-model="payType">
        <el-radio-button v-for="item in PAY_TYPE_OPTIONS" :key="item.value" :label="item.value">
          {{ item.label }}
        </el-radio-button>
      </el-radio-group>
      <template #footer>
        <el-button @click="payDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handlePay">确认支付</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.order-page__head,
.order-page__actions {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: flex-start;
}

.order-page__no {
  color: var(--color-muted);
  font-size: 12px;
}

.order-page__head h3 {
  margin: 10px 0 0;
  color: var(--color-title);
  font-size: 28px;
}

.order-page__head p {
  margin: 10px 0 0;
  color: var(--color-body);
}

.order-page__actions {
  margin-top: 18px;
  align-items: center;
}
</style>
