<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import MetricCard from '@/components/common/MetricCard.vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { commonApi, orderApi, shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CouponOrderVO, ShopVO } from '@/types/models';
import { ORDER_STATUS_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime, formatNumber } from '@/utils/format';

const authStore = useAuthStore();

const loading = ref(false);
const shopTotal = ref(0);
const couponTotal = ref(0);
const orderTotal = ref(0);
const userCouponTotal = ref(0);
const categoryTotal = ref(0);
const gmvSnapshot = ref(0);
const topShops = ref<ShopVO[]>([]);
const recentOrders = ref<CouponOrderVO[]>([]);
const orderStats = ref<Array<{ label: string; count: number; value: number }>>([]);

const welcomeText = computed(() =>
  authStore.currentUser?.userRole === 'admin'
    ? '从平台视角快速查看店铺规模、券活动和订单流转，方便每天巡检。'
    : '从门店视角快速查看热门店铺、订单状态和交易快照，做日常复盘更方便。',
);

async function loadOverview() {
  loading.value = true;
  try {
    const [shopsPage, couponsPage, ordersPage, userCouponsPage, categories] = await Promise.all([
      shopApi.listShops({
        current: 1,
        pageSize: 8,
        businessStatus: 1,
        auditStatus: 1,
        sortField: 'avgScore',
        sortOrder: 'descend',
      }),
      shopApi.listCoupons({
        current: 1,
        pageSize: 1,
        sortField: 'id',
        sortOrder: 'descend',
      }),
      orderApi.listOrders({
        current: 1,
        pageSize: 8,
        sortField: 'id',
        sortOrder: 'descend',
      }),
      orderApi.listUserCoupons({
        current: 1,
        pageSize: 1,
        sortField: 'id',
        sortOrder: 'descend',
      }),
      commonApi.getCategories(),
    ]);

    shopTotal.value = shopsPage.total;
    couponTotal.value = couponsPage.total;
    orderTotal.value = ordersPage.total;
    userCouponTotal.value = userCouponsPage.total;
    categoryTotal.value = categories.length;
    topShops.value = shopsPage.records;
    recentOrders.value = ordersPage.records;
    orderStats.value = buildOrderStats(ordersPage.records);
    gmvSnapshot.value = ordersPage.records.reduce((sum, item) => sum + Number(item.payAmount || item.totalAmount || 0), 0);
  } finally {
    loading.value = false;
  }
}

function buildOrderStats(records: CouponOrderVO[]) {
  const total = records.length || 1;
  return ORDER_STATUS_OPTIONS.map((option) => {
    const count = records.filter((item) => item.status === option.value).length;
    return {
      label: option.label,
      count,
      value: Math.round((count / total) * 100),
    };
  });
}

onMounted(loadOverview);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero dashboard-hero--split">
      <div>
        <div class="section-eyebrow">Overview</div>
        <h1 class="dashboard-hero__title">经营总览</h1>
        <p class="dashboard-hero__copy">{{ welcomeText }}</p>
      </div>

      <div class="overview-page__hero-side">
        <div class="soft-card overview-page__hero-box">
          <span>分类数量</span>
          <strong>{{ categoryTotal }}</strong>
        </div>
        <div class="soft-card overview-page__hero-box">
          <span>订单快照 GMV</span>
          <strong>{{ formatCurrency(gmvSnapshot) }}</strong>
        </div>
        <el-button round @click="loadOverview">刷新数据</el-button>
      </div>
    </section>

    <section class="panel-grid">
      <MetricCard title="店铺规模" :value="formatNumber(shopTotal)" description="当前可被检索到的店铺数量" />
      <MetricCard title="券活动" :value="formatNumber(couponTotal)" description="平台正在管理的活动总量" accent="#1b8a7a" />
      <MetricCard title="订单总量" :value="formatNumber(orderTotal)" description="当前订单数据规模" accent="#ffb347" />
      <MetricCard title="用户券" :value="formatNumber(userCouponTotal)" description="已经发放到用户账户里的券" accent="#c56d2d" />
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Top shops</div>
            <h3>高分店铺</h3>
            <p>从真实店铺数据里挑出评分靠前的门店，快速把握优质供给。</p>
          </div>
          <el-tag round>{{ formatNumber(categoryTotal) }} 个分类</el-tag>
        </div>

        <el-table :data="topShops" v-loading="loading" empty-text="暂无店铺数据">
          <el-table-column prop="name" label="店铺" min-width="200" />
          <el-table-column prop="city" label="城市" width="110" />
          <el-table-column label="评分" width="120">
            <template #default="{ row }">{{ row.avgScore || 0 }}</template>
          </el-table-column>
          <el-table-column label="收藏数" width="120">
            <template #default="{ row }">{{ formatNumber(row.favoriteCount) }}</template>
          </el-table-column>
          <el-table-column label="评论数" width="120">
            <template #default="{ row }">{{ formatNumber(row.commentCount) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <div class="dashboard-stack">
        <div class="surface dashboard-panel">
          <div class="dashboard-panel__head">
            <div>
              <div class="section-eyebrow">Order composition</div>
              <h3>订单状态分布</h3>
            </div>
          </div>

          <div class="overview-page__progress-list">
            <div v-for="item in orderStats" :key="item.label" class="overview-page__progress-item">
              <div class="overview-page__progress-title">
                <span>{{ item.label }}</span>
                <strong>{{ item.count }} 单</strong>
              </div>
              <el-progress :percentage="item.value" :show-text="false" />
            </div>
          </div>
        </div>

        <div class="surface dashboard-panel">
          <div class="dashboard-panel__head">
            <div>
              <div class="section-eyebrow">Highlights</div>
              <h3>重点门店</h3>
            </div>
          </div>

          <div class="overview-page__highlights">
            <div v-for="shopItem in topShops.slice(0, 3)" :key="shopItem.id" class="soft-card overview-page__highlight-item">
              <strong>{{ shopItem.name }}</strong>
              <span>{{ shopItem.city || '城市待补充' }} · {{ shopItem.avgScore || 0 }} 分</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <section class="surface dashboard-panel">
      <div class="dashboard-panel__head">
        <div>
          <div class="section-eyebrow">Recent transactions</div>
          <h3>最近订单</h3>
          <p>直接查看最新交易状态，便于第一时间发现支付、取消和退款变化。</p>
        </div>
      </div>

      <el-table :data="recentOrders" v-loading="loading" empty-text="暂无订单数据">
        <el-table-column prop="orderNo" label="订单号" min-width="180" />
        <el-table-column label="优惠信息" min-width="220">
          <template #default="{ row }">
            <div>
              <strong>{{ row.couponVO?.title }}</strong>
              <p>{{ row.shopVO?.name }}</p>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="金额" width="130">
          <template #default="{ row }">{{ formatCurrency(row.payAmount || row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <StatusTag :value="row.status" :options="ORDER_STATUS_OPTIONS" />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>

<style scoped lang="scss">
.overview-page__hero-side {
  display: grid;
  gap: 14px;
  align-content: start;
}

.overview-page__hero-box {
  padding: 18px;
}

.overview-page__hero-box span {
  display: block;
  color: var(--color-muted);
  font-size: 12px;
}

.overview-page__hero-box strong {
  display: block;
  margin-top: 8px;
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 28px;
}

.overview-page__progress-list,
.overview-page__highlights {
  display: grid;
  gap: 18px;
}

.overview-page__progress-title {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
  color: var(--color-body);
}

.overview-page__highlight-item {
  padding: 18px;
}

.overview-page__highlight-item strong {
  display: block;
  color: var(--color-title);
}

.overview-page__highlight-item span {
  display: block;
  margin-top: 6px;
  color: var(--color-body);
  font-size: 13px;
}
</style>
