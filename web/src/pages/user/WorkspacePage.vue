<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useUserWorkspace } from '@/composables/useUserWorkspace';
import { ORDER_STATUS_OPTIONS, USER_COUPON_STATUS_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime, getCoverImage } from '@/utils/format';

const {
  authStore,
  favoritesLoading,
  couponsLoading,
  ordersLoading,
  favoriteSpotlight,
  recentOrders,
  expiringCoupons,
  summaryCards,
  loadAll,
} = useUserWorkspace();

onMounted(loadAll);
</script>

<template>
  <div class="workspace-page">
    <section class="workspace-page__hero surface">
      <div class="workspace-page__hero-main">
        <div class="workspace-page__profile">
          <el-avatar :size="88" :src="authStore.currentUser?.avatar">
            {{ authStore.currentUser?.userName?.slice(0, 1) }}
          </el-avatar>
          <div>
            <h1>{{ authStore.currentUser?.userName || authStore.currentUser?.userAccount }}</h1>
            <p>{{ authStore.currentUser?.userProfile || '喜欢的店、买过的券和下单记录都在这里。' }}</p>
            <div class="workspace-page__meta">
              <span>账号 {{ authStore.currentUser?.userAccount }}</span>
              <span>{{ authStore.currentUser?.userPhone || '暂未填写手机号' }}</span>
            </div>
          </div>
        </div>

        <div class="workspace-page__actions">
          <router-link to="/shops">
            <el-button type="primary" round>继续找店</el-button>
          </router-link>
          <router-link to="/dashboard/orders">
            <el-button round plain>查看订单</el-button>
          </router-link>
          <router-link to="/dashboard/settings">
            <el-button round plain>编辑资料</el-button>
          </router-link>
        </div>
      </div>
    </section>

    <section class="workspace-page__summary">
      <div v-for="item in summaryCards" :key="item.label" class="surface workspace-page__summary-card">
        <span>{{ item.label }}</span>
        <strong>{{ item.value }}</strong>
        <p>{{ item.note }}</p>
      </div>
    </section>

    <section class="workspace-page__body">
      <div class="workspace-page__main">
        <div class="surface workspace-page__panel">
          <div class="workspace-page__panel-head">
            <h2>我的收藏</h2>
            <router-link to="/dashboard/favorites">查看全部</router-link>
          </div>

          <div v-if="favoriteSpotlight" v-loading="favoritesLoading" class="workspace-page__favorite">
            <img
              :src="getCoverImage(favoriteSpotlight.shopVO?.coverImage || favoriteSpotlight.shopVO?.mediaList?.[0]?.url)"
              :alt="favoriteSpotlight.shopVO?.name"
            />
            <div>
              <strong>{{ favoriteSpotlight.shopVO?.name }}</strong>
              <p>{{ favoriteSpotlight.shopVO?.description || '这家店已经被你留在收藏夹里。' }}</p>
              <div class="workspace-page__meta">
                <span>{{ favoriteSpotlight.shopVO?.avgScore || 0 }} 分</span>
                <span>{{ favoriteSpotlight.shopVO?.city || '附近' }}</span>
              </div>
              <router-link :to="`/shops/${favoriteSpotlight.shopId}`">
                <el-button type="primary" round>进入店铺</el-button>
              </router-link>
            </div>
          </div>

          <el-empty v-else description="还没有收藏任何店铺" />
        </div>

        <div class="surface workspace-page__panel">
          <div class="workspace-page__panel-head">
            <h2>最近订单</h2>
            <router-link to="/dashboard/orders">全部订单</router-link>
          </div>

          <div v-if="recentOrders.length" v-loading="ordersLoading" class="workspace-page__list">
            <article v-for="order in recentOrders" :key="order.id" class="workspace-page__item">
              <div>
                <strong>{{ order.couponVO?.title }}</strong>
                <p>{{ order.shopVO?.name }}</p>
                <span>{{ formatDateTime(order.createTime) }}</span>
              </div>
              <div class="workspace-page__item-side">
                <StatusTag :value="order.status" :options="ORDER_STATUS_OPTIONS" />
                <strong>{{ formatCurrency(order.payAmount || order.totalAmount) }}</strong>
              </div>
            </article>
          </div>

          <el-empty v-else description="还没有订单记录" />
        </div>
      </div>

      <aside class="workspace-page__side">
        <div class="surface workspace-page__panel">
          <div class="workspace-page__panel-head">
            <h2>快到期的券</h2>
            <router-link to="/dashboard/coupons">我的券包</router-link>
          </div>

          <div v-if="expiringCoupons.length" v-loading="couponsLoading" class="workspace-page__list">
            <article v-for="coupon in expiringCoupons" :key="coupon.id" class="workspace-page__item">
              <div>
                <strong>{{ coupon.couponVO?.title }}</strong>
                <p>{{ coupon.shopVO?.name }}</p>
                <span>到期 {{ formatDateTime(coupon.expireTime, 'MM-DD HH:mm') }}</span>
              </div>
              <StatusTag :value="coupon.status" :options="USER_COUPON_STATUS_OPTIONS" />
            </article>
          </div>

          <el-empty v-else description="当前没有待使用的券" />
        </div>

        <div class="surface workspace-page__panel">
          <div class="workspace-page__panel-head">
            <h2>常用入口</h2>
          </div>
          <div class="workspace-page__entry-list">
            <router-link to="/dashboard/favorites">我的收藏</router-link>
            <router-link to="/dashboard/coupons">我的券包</router-link>
            <router-link to="/dashboard/orders">我的订单</router-link>
            <router-link to="/dashboard/settings">资料设置</router-link>
          </div>
        </div>
      </aside>
    </section>
  </div>
</template>

<style scoped lang="scss">
.workspace-page {
  display: grid;
  gap: 24px;
}

.workspace-page__hero {
  padding: 24px;
}

.workspace-page__hero-main {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  align-items: center;
}

.workspace-page__profile {
  display: flex;
  gap: 18px;
  align-items: center;
}

.workspace-page__profile h1 {
  margin: 0;
  color: var(--color-title);
  font-size: 34px;
}

.workspace-page__profile p {
  margin: 10px 0 0;
  color: var(--color-body);
  line-height: 1.78;
}

.workspace-page__meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 14px;
  margin-top: 12px;
  color: var(--color-muted);
  font-size: 13px;
}

.workspace-page__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.workspace-page__summary {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.workspace-page__summary-card {
  padding: 20px;
}

.workspace-page__summary-card span {
  color: var(--color-muted);
  font-size: 12px;
}

.workspace-page__summary-card strong {
  display: block;
  margin-top: 10px;
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 32px;
}

.workspace-page__summary-card p {
  margin: 10px 0 0;
  color: var(--color-body);
  line-height: 1.7;
  font-size: 13px;
}

.workspace-page__body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 20px;
}

.workspace-page__main,
.workspace-page__side {
  display: grid;
  gap: 20px;
}

.workspace-page__panel {
  padding: 22px;
}

.workspace-page__panel-head {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.workspace-page__panel-head h2 {
  margin: 0;
  color: var(--color-title);
  font-size: 22px;
}

.workspace-page__panel-head a {
  color: #ff7a00;
  text-decoration: none;
  font-size: 13px;
  font-weight: 700;
}

.workspace-page__favorite {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 18px;
  margin-top: 18px;
}

.workspace-page__favorite img {
  width: 100%;
  height: 200px;
  border-radius: 18px;
  object-fit: cover;
}

.workspace-page__favorite strong,
.workspace-page__item strong {
  color: var(--color-title);
  font-size: 20px;
}

.workspace-page__favorite p,
.workspace-page__item p,
.workspace-page__item span {
  margin: 10px 0 0;
  color: var(--color-body);
  line-height: 1.74;
}

.workspace-page__list,
.workspace-page__entry-list {
  display: grid;
  gap: 14px;
  margin-top: 18px;
}

.workspace-page__item {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 16px;
  border-radius: 16px;
  background: #fff9ef;
  border: 1px solid rgba(255, 180, 0, 0.16);
}

.workspace-page__item-side {
  display: grid;
  justify-items: end;
  gap: 10px;
}

.workspace-page__item-side strong {
  font-size: 18px;
}

.workspace-page__entry-list a {
  padding: 14px 16px;
  border-radius: 14px;
  background: #fff8e8;
  color: #7a5d2c;
  text-decoration: none;
  font-weight: 600;
}

@media (max-width: 1100px) {
  .workspace-page__summary,
  .workspace-page__body {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .workspace-page__hero-main,
  .workspace-page__summary,
  .workspace-page__body,
  .workspace-page__favorite {
    grid-template-columns: 1fr;
  }

  .workspace-page__hero-main {
    display: grid;
  }

  .workspace-page__profile,
  .workspace-page__item {
    flex-direction: column;
    align-items: flex-start;
  }

  .workspace-page__item-side {
    justify-items: start;
  }
}
</style>
