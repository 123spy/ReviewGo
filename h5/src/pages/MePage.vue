<script setup lang="ts">
import { ArrowRight, StarFilled, Tickets, User } from '@element-plus/icons-vue';
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { orderApi, shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CouponOrderVO, FavoriteVO, UserCouponVO } from '@/types/models';
import { formatCurrency, formatDateTime } from '@/utils/format';
import H5SectionHeader from '@/components/H5SectionHeader.vue';

const router = useRouter();
const authStore = useAuthStore();

const favorites = ref<FavoriteVO[]>([]);
const orders = ref<CouponOrderVO[]>([]);
const userCoupons = ref<UserCouponVO[]>([]);

const summary = computed(() => ({
  favorites: favorites.value.length,
  orders: orders.value.length,
  coupons: userCoupons.value.length,
}));

async function loadData() {
  if (!authStore.initialized) {
    await authStore.loadCurrentUser();
  }
  if (!authStore.isLoggedIn) {
    return;
  }

  const [favoritePage, orderPage, couponPage] = await Promise.all([
    shopApi.listFavorites({ current: 1, pageSize: 4, sortField: 'id', sortOrder: 'descend' }),
    orderApi.listOrders({ current: 1, pageSize: 4, sortField: 'id', sortOrder: 'descend' }),
    orderApi.listUserCoupons({ current: 1, pageSize: 4, sortField: 'id', sortOrder: 'descend' }),
  ]);

  favorites.value = favoritePage.records;
  orders.value = orderPage.records;
  userCoupons.value = couponPage.records;
}

async function logout() {
  await authStore.logout();
  favorites.value = [];
  orders.value = [];
  userCoupons.value = [];
  router.push({ name: 'home' });
}

onMounted(loadData);
</script>

<template>
  <div class="h5-page h5-me-page">
    <section v-if="authStore.isLoggedIn" class="h5-card h5-me-profile">
      <div class="h5-me-profile__main">
        <div class="h5-me-profile__avatar">
          <img v-if="authStore.currentUser?.avatar" :src="authStore.currentUser.avatar" :alt="authStore.currentUser?.userName" />
          <el-icon v-else><User /></el-icon>
        </div>
        <div>
          <strong>{{ authStore.currentUser?.userName || authStore.currentUser?.userAccount || '已登录用户' }}</strong>
          <p>{{ authStore.currentUser?.userProfile || authStore.currentUser?.userPhone || '欢迎回来，继续管理你的收藏、优惠券和订单。' }}</p>
        </div>
      </div>
      <div class="h5-me-profile__stats">
        <article>
          <strong>{{ summary.favorites }}</strong>
          <span>收藏店铺</span>
        </article>
        <article>
          <strong>{{ summary.orders }}</strong>
          <span>订单记录</span>
        </article>
        <article>
          <strong>{{ summary.coupons }}</strong>
          <span>券包数量</span>
        </article>
      </div>
      <button type="button" class="h5-secondary-button h5-me-profile__logout" @click="logout">退出登录</button>
    </section>

    <section v-else class="h5-card h5-me-guest">
      <span class="h5-pill">Account Center</span>
      <h1>登录后就能把收藏、优惠券和订单都集中到这个网页工作区里。</h1>
      <p>这里更像一个网页版个人中心，而不是移动端“我的”页。重点是快速回看历史内容和继续操作。</p>
      <button type="button" class="h5-primary-button h5-me-guest__button" @click="router.push({ name: 'login' })">去登录</button>
    </section>

    <section class="h5-me-grid">
      <article class="h5-card h5-me-section">
        <H5SectionHeader title="最近收藏" caption="回看你最近标记过的店铺。" />
        <div v-if="favorites.length" class="h5-me-list">
          <router-link v-for="favorite in favorites" :key="favorite.id" :to="{ name: 'shop-detail', params: { id: favorite.shopId } }" class="h5-me-item">
            <div>
              <strong>{{ favorite.shopVO?.name || '店铺' }}</strong>
              <p>{{ favorite.shopVO?.address || '点击查看详情' }}</p>
            </div>
            <el-icon><ArrowRight /></el-icon>
          </router-link>
        </div>
        <div v-else class="h5-empty">还没有收藏记录，先去发现页看看感兴趣的店。</div>
      </article>

      <article class="h5-card h5-me-section">
        <H5SectionHeader title="最近订单" caption="优先展示最新的下单记录。" />
        <div v-if="orders.length" class="h5-me-order-list">
          <article v-for="order in orders" :key="order.id" class="h5-me-order">
            <div>
              <strong>{{ order.shopVO?.name || '店铺订单' }}</strong>
              <p>{{ formatDateTime(order.createTime, 'MM-DD HH:mm') }}</p>
            </div>
            <span>{{ formatCurrency(order.payAmount || order.totalAmount) }}</span>
          </article>
        </div>
        <div v-else class="h5-empty">目前还没有订单记录。</div>
      </article>
    </section>

    <section class="h5-card h5-me-section">
      <H5SectionHeader title="我的券包" caption="把可用优惠整理成更适合网页查看的卡片列表。" />
      <div v-if="userCoupons.length" class="h5-me-coupon-list">
        <article v-for="coupon in userCoupons" :key="coupon.id" class="h5-me-coupon">
          <div class="h5-me-coupon__icon">
            <el-icon><Tickets /></el-icon>
          </div>
          <div>
            <strong>{{ coupon.couponVO?.title || coupon.shopVO?.name || '优惠券' }}</strong>
            <p>{{ coupon.code || '到店后出示券码' }}</p>
          </div>
          <span class="h5-me-coupon__badge">
            <el-icon><StarFilled /></el-icon>
            {{ coupon.status ?? 0 }}
          </span>
        </article>
      </div>
      <div v-else class="h5-empty">券包还是空的，去首页看看有没有适合你的优惠。</div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.h5-me-profile,
.h5-me-guest,
.h5-me-section {
  padding: 28px;
}

.h5-me-profile {
  display: grid;
  grid-template-columns: minmax(0, 1fr) repeat(3, 160px) auto;
  gap: 18px;
  align-items: center;
}

.h5-me-profile__main {
  display: grid;
  grid-template-columns: 84px minmax(0, 1fr);
  gap: 16px;
  align-items: center;
}

.h5-me-profile__avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 84px;
  height: 84px;
  overflow: hidden;
  border-radius: 26px;
  background: linear-gradient(135deg, rgba(255, 111, 60, 0.18), rgba(47, 118, 255, 0.14));
  color: var(--h5-primary);
  font-size: 34px;
}

.h5-me-profile__avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.h5-me-profile strong,
.h5-me-guest h1,
.h5-me-item strong,
.h5-me-order strong,
.h5-me-coupon strong {
  color: var(--h5-text);
}

.h5-me-profile p,
.h5-me-guest p,
.h5-me-item p,
.h5-me-order p,
.h5-me-coupon p {
  margin: 8px 0 0;
  color: var(--h5-text-soft);
  font-size: 14px;
  line-height: 1.7;
}

.h5-me-profile__stats article {
  padding: 18px 16px;
  border-radius: 20px;
  background: #f5f7fb;
  text-align: center;
}

.h5-me-profile__stats strong {
  display: block;
  font-size: 28px;
}

.h5-me-profile__stats span {
  display: block;
  margin-top: 6px;
  color: var(--h5-text-muted);
  font-size: 12px;
}

.h5-me-profile__logout,
.h5-me-guest__button {
  padding: 14px 18px;
}

.h5-me-guest h1 {
  margin: 18px 0 0;
  max-width: 760px;
  font-family: 'Outfit', 'Noto Sans SC', sans-serif;
  font-size: 38px;
  line-height: 1.12;
}

.h5-me-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.h5-me-list,
.h5-me-order-list,
.h5-me-coupon-list {
  display: grid;
  gap: 12px;
  margin-top: 20px;
}

.h5-me-item,
.h5-me-order,
.h5-me-coupon {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 16px 18px;
  border-radius: 20px;
  background: #f7f9fc;
  text-decoration: none;
}

.h5-me-order span {
  color: var(--h5-primary-deep);
  font-size: 15px;
  font-weight: 800;
  white-space: nowrap;
}

.h5-me-coupon__icon,
.h5-me-coupon__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  border-radius: 12px;
}

.h5-me-coupon__icon {
  background: rgba(255, 111, 60, 0.1);
  color: var(--h5-primary);
}

.h5-me-coupon__badge {
  background: rgba(47, 118, 255, 0.1);
  color: var(--h5-accent);
  font-size: 12px;
  font-weight: 700;
}

@media (max-width: 1180px) {
  .h5-me-profile {
    grid-template-columns: 1fr;
  }

  .h5-me-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .h5-me-profile,
  .h5-me-guest,
  .h5-me-section {
    padding: 20px;
  }

  .h5-me-guest h1 {
    font-size: 32px;
  }

  .h5-me-item,
  .h5-me-order,
  .h5-me-coupon {
    align-items: start;
    flex-direction: column;
  }
}
</style>
