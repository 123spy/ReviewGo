<script setup lang="ts">
import { onMounted } from 'vue';
import MetricCard from '@/components/common/MetricCard.vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useAdminConsole } from '@/composables/useAdminConsole';
import { ORDER_STATUS_OPTIONS, SHOP_AUDIT_STATUS_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime } from '@/utils/format';

const { usersState, shopsState, couponsState, ordersState, summaryCards, refreshAll } = useAdminConsole();

onMounted(refreshAll);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero dashboard-hero--split">
      <div>
        <div class="section-eyebrow">Platform home</div>
        <h1 class="dashboard-hero__title">平台首页</h1>
        <p class="dashboard-hero__copy">把平台的用户、店铺、活动和订单拆成独立页面管理，同时保留一个集中总览入口。</p>
        <div class="dashboard-hero__actions">
          <router-link to="/dashboard/admin/users">
            <el-button type="primary" round>用户管理</el-button>
          </router-link>
          <router-link to="/dashboard/admin/shops">
            <el-button round plain>店铺管理</el-button>
          </router-link>
          <router-link to="/dashboard/admin/orders">
            <el-button round plain>订单管理</el-button>
          </router-link>
        </div>
      </div>

      <div class="admin-home__hero-card soft-card">
        <span>平台看板</span>
        <strong>{{ ordersState.total }}</strong>
        <p>当前可检索的订单总量，会随筛选和刷新同步变化。</p>
      </div>
    </section>

    <section class="panel-grid">
      <MetricCard
        v-for="item in summaryCards"
        :key="item.label"
        :title="item.label"
        :value="String(item.value)"
        description="平台实时数据总览"
      />
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Users</div>
            <h3>最新用户</h3>
          </div>
          <router-link to="/dashboard/admin/users">
            <el-button text>全部用户</el-button>
          </router-link>
        </div>

        <el-table :data="usersState.list.slice(0, 6)" v-loading="usersState.loading" empty-text="暂无用户">
          <el-table-column prop="userName" label="昵称" min-width="140" />
          <el-table-column prop="userAccount" label="账号" min-width="140" />
          <el-table-column prop="userRole" label="角色" width="110" />
          <el-table-column label="创建时间" min-width="170">
            <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Shops</div>
            <h3>最新店铺</h3>
          </div>
          <router-link to="/dashboard/admin/shops">
            <el-button text>全部店铺</el-button>
          </router-link>
        </div>

        <el-table :data="shopsState.list.slice(0, 6)" v-loading="shopsState.loading" empty-text="暂无店铺">
          <el-table-column prop="name" label="店铺" min-width="180" />
          <el-table-column prop="city" label="城市" width="100" />
          <el-table-column label="审核" width="110">
            <template #default="{ row }">
              <StatusTag :value="row.auditStatus" :options="SHOP_AUDIT_STATUS_OPTIONS" />
            </template>
          </el-table-column>
          <el-table-column label="评分" width="90">
            <template #default="{ row }">{{ row.avgScore || 0 }}</template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Campaigns</div>
            <h3>最新券活动</h3>
          </div>
          <router-link to="/dashboard/admin/coupons">
            <el-button text>全部活动</el-button>
          </router-link>
        </div>

        <div v-if="couponsState.list.length" class="admin-home__list">
          <article v-for="coupon in couponsState.list.slice(0, 5)" :key="coupon.id" class="soft-card admin-home__item">
            <div>
              <strong>{{ coupon.title }}</strong>
              <p>{{ coupon.description || '活动文案待补充' }}</p>
            </div>
            <span>{{ formatCurrency(coupon.discountPrice) }}</span>
          </article>
        </div>
        <el-empty v-else description="暂无活动" />
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Orders</div>
            <h3>最新订单</h3>
          </div>
          <router-link to="/dashboard/admin/orders">
            <el-button text>全部订单</el-button>
          </router-link>
        </div>

        <div v-if="ordersState.list.length" class="admin-home__list">
          <article v-for="order in ordersState.list.slice(0, 5)" :key="order.id" class="soft-card admin-home__item">
            <div>
              <strong>{{ order.orderNo }}</strong>
              <p>{{ order.shopVO?.name }}</p>
            </div>
            <div class="admin-home__item-side">
              <StatusTag :value="order.status" :options="ORDER_STATUS_OPTIONS" />
              <span>{{ formatCurrency(order.payAmount || order.totalAmount) }}</span>
            </div>
          </article>
        </div>
        <el-empty v-else description="暂无订单" />
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.admin-home__hero-card,
.admin-home__item {
  padding: 20px;
}

.admin-home__hero-card {
  display: grid;
  align-content: center;
  gap: 10px;
}

.admin-home__hero-card span {
  color: var(--color-muted);
  font-size: 12px;
}

.admin-home__hero-card strong {
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 34px;
}

.admin-home__hero-card p,
.admin-home__item p,
.admin-home__item span {
  margin: 0;
  color: var(--color-body);
  line-height: 1.7;
}

.admin-home__list {
  display: grid;
  gap: 14px;
}

.admin-home__item,
.admin-home__item-side {
  display: flex;
  justify-content: space-between;
  gap: 14px;
  align-items: flex-start;
}

.admin-home__item strong {
  color: var(--color-title);
}

.admin-home__item p {
  margin-top: 8px;
}

.admin-home__item-side {
  flex-direction: column;
  align-items: flex-end;
}
</style>
