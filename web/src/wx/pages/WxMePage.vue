<script setup lang="ts">
import { ArrowRight, Tickets, StarFilled, User } from '@element-plus/icons-vue';
import { computed, onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { orderApi, shopApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';
import type { CouponOrderVO, FavoriteVO, UserCouponVO } from '@/types/models';
import { formatCurrency, formatDateTime } from '@/utils/format';
import WxSectionHeader from '@/wx/components/WxSectionHeader.vue';

const router = useRouter();
const authStore = useAuthStore();

const loading = ref(false);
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

  loading.value = true;
  try {
    const [favoritePage, orderPage, couponPage] = await Promise.all([
      shopApi.listFavorites({ current: 1, pageSize: 3, sortField: 'id', sortOrder: 'descend' }),
      orderApi.listOrders({ current: 1, pageSize: 3, sortField: 'id', sortOrder: 'descend' }),
      orderApi.listUserCoupons({ current: 1, pageSize: 3, sortField: 'id', sortOrder: 'descend' }),
    ]);

    favorites.value = favoritePage.records;
    orders.value = orderPage.records;
    userCoupons.value = couponPage.records;
  } finally {
    loading.value = false;
  }
}

async function logout() {
  await authStore.logout();
  favorites.value = [];
  orders.value = [];
  userCoupons.value = [];
  router.push({ name: 'wx-home' });
}

onMounted(loadData);
</script>

<template>
  <div class="wx-page">
    <section v-if="authStore.isLoggedIn" class="wx-card wx-me-profile">
      <div class="wx-me-profile__head">
        <div class="wx-me-profile__avatar">
          <img v-if="authStore.currentUser?.avatar" :src="authStore.currentUser.avatar" :alt="authStore.currentUser?.userName" />
          <el-icon v-else><User /></el-icon>
        </div>
        <div>
          <strong>{{ authStore.currentUser?.userName || authStore.currentUser?.userAccount || '已登录用户' }}</strong>
          <p>{{ authStore.currentUser?.userProfile || authStore.currentUser?.userPhone || '欢迎回来，继续看看今天想去哪家店。' }}</p>
        </div>
      </div>
      <div class="wx-me-profile__stats">
        <article>
          <strong>{{ summary.favorites }}</strong>
          <span>收藏</span>
        </article>
        <article>
          <strong>{{ summary.orders }}</strong>
          <span>订单</span>
        </article>
        <article>
          <strong>{{ summary.coupons }}</strong>
          <span>券包</span>
        </article>
      </div>
      <button type="button" class="wx-me-profile__logout" @click="logout">退出登录</button>
    </section>

    <section v-else class="wx-card wx-me-guest">
      <span class="wx-pill">Mobile Account</span>
      <h1>登录后可以把收藏、券包和订单都装进这个手机端页面里。</h1>
      <p>这里不做复杂后台入口，而是更像小程序里的“我的”页，重点放在个人信息和常用内容回看。</p>
      <button type="button" class="wx-safe-button wx-me-guest__button" @click="router.push({ name: 'wx-login' })">
        去登录
      </button>
    </section>

    <section class="wx-card wx-me-section">
      <WxSectionHeader title="最近收藏" caption="保留最近操作痕迹，让移动端回访更顺手。" />
      <div v-if="favorites.length" class="wx-me-list">
        <router-link
          v-for="favorite in favorites"
          :key="favorite.id"
          :to="{ name: 'wx-shop-detail', params: { id: favorite.shopId } }"
          class="wx-me-item"
        >
          <div>
            <strong>{{ favorite.shopVO?.name || '店铺' }}</strong>
            <p>{{ favorite.shopVO?.address || '点击查看详情' }}</p>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </router-link>
      </div>
      <div v-else class="wx-empty">还没有收藏记录，先去首页逛逛吧。</div>
    </section>

    <section class="wx-card wx-me-section">
      <WxSectionHeader title="最近订单" caption="把最常回看的内容放在手机端的前排。" />
      <div v-if="orders.length" class="wx-me-order-list">
        <article v-for="order in orders" :key="order.id" class="wx-me-order">
          <div>
            <strong>{{ order.shopVO?.name || '店铺订单' }}</strong>
            <p>{{ formatDateTime(order.createTime, 'MM-DD HH:mm') }}</p>
          </div>
          <span>{{ formatCurrency(order.payAmount || order.totalAmount) }}</span>
        </article>
      </div>
      <div v-else class="wx-empty">目前还没有订单记录。</div>
    </section>

    <section class="wx-card wx-me-section">
      <WxSectionHeader title="我的券包" caption="适合做成手机票夹感，而不是桌面端的长表格。" />
      <div v-if="userCoupons.length" class="wx-me-coupon-list">
        <article v-for="coupon in userCoupons" :key="coupon.id" class="wx-me-coupon">
          <div class="wx-me-coupon__icon">
            <el-icon><Tickets /></el-icon>
          </div>
          <div>
            <strong>{{ coupon.couponVO?.title || coupon.shopVO?.name || '优惠券' }}</strong>
            <p>{{ coupon.code || '到店后出示券码' }}</p>
          </div>
          <span class="wx-me-coupon__badge">
            <el-icon><StarFilled /></el-icon>
            {{ coupon.status ?? 0 }}
          </span>
        </article>
      </div>
      <div v-else class="wx-empty">你的券包还是空的，去首页看看有没有合适的优惠。</div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.wx-me-profile,
.wx-me-guest,
.wx-me-section {
  padding: 18px;
}

.wx-me-profile__head {
  display: grid;
  grid-template-columns: 64px minmax(0, 1fr);
  gap: 14px;
  align-items: center;
}

.wx-me-profile__avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 64px;
  height: 64px;
  border-radius: 22px;
  background: linear-gradient(135deg, rgba(255, 107, 53, 0.18), rgba(53, 120, 255, 0.14));
  color: var(--wx-primary);
  font-size: 28px;
  overflow: hidden;
}

.wx-me-profile__avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.wx-me-profile strong,
.wx-me-guest h1,
.wx-me-item strong,
.wx-me-order strong,
.wx-me-coupon strong {
  color: var(--wx-text);
}

.wx-me-profile p,
.wx-me-guest p,
.wx-me-item p,
.wx-me-order p,
.wx-me-coupon p {
  margin: 8px 0 0;
  color: var(--wx-text-soft);
  font-size: 13px;
  line-height: 1.6;
}

.wx-me-profile__stats {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 18px;
}

.wx-me-profile__stats article {
  padding: 16px 12px;
  border-radius: 20px;
  background: #f5f7fb;
  text-align: center;
}

.wx-me-profile__stats strong {
  display: block;
  font-size: 24px;
}

.wx-me-profile__stats span {
  display: block;
  margin-top: 6px;
  color: var(--wx-text-muted);
  font-size: 12px;
}

.wx-me-profile__logout,
.wx-me-guest__button {
  width: 100%;
  height: 48px;
  margin-top: 18px;
}

.wx-me-guest h1 {
  margin: 16px 0 0;
  font-size: 28px;
  line-height: 1.14;
}

.wx-me-list,
.wx-me-order-list,
.wx-me-coupon-list {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.wx-me-item,
.wx-me-order,
.wx-me-coupon {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 20px;
  background: #f7f9fc;
  text-decoration: none;
}

.wx-me-order span {
  color: var(--wx-primary-deep);
  font-size: 15px;
  font-weight: 800;
  white-space: nowrap;
}

.wx-me-coupon__icon,
.wx-me-coupon__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 12px;
}

.wx-me-coupon__icon {
  background: rgba(255, 107, 53, 0.1);
  color: var(--wx-primary);
}

.wx-me-coupon__badge {
  background: rgba(53, 120, 255, 0.1);
  color: var(--wx-accent);
  font-size: 12px;
  font-weight: 700;
}
</style>
