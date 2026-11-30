<script setup lang="ts">
import { onMounted } from 'vue';
import MetricCard from '@/components/common/MetricCard.vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useMerchantConsole } from '@/composables/useMerchantConsole';
import { SHOP_BUSINESS_STATUS_OPTIONS } from '@/utils/constants';
import { getCoverImage } from '@/utils/format';

const { shops, shopsLoading, selectedShop, latestComments, latestRatings, averageScore, summaryCards, refreshAll, selectShop } =
  useMerchantConsole();

onMounted(refreshAll);
</script>

<template>
  <div class="dashboard-page">
    <template v-if="shops.length">
      <section class="surface dashboard-hero dashboard-hero--split">
        <div>
          <div class="section-eyebrow">Merchant home</div>
          <h1 class="dashboard-hero__title">{{ selectedShop?.name || '商家首页' }}</h1>
          <p class="dashboard-hero__copy">把门店内容、活动、评价和素材拆开查看，日常维护会更顺手。</p>
          <div class="dashboard-meta">
            <span>{{ selectedShop?.city || '城市待补充' }}</span>
            <span>{{ selectedShop?.address || '地址待补充' }}</span>
            <StatusTag :value="selectedShop?.businessStatus" :options="SHOP_BUSINESS_STATUS_OPTIONS" />
          </div>
          <div class="dashboard-hero__actions">
            <router-link to="/dashboard/merchant/shops">
              <el-button type="primary" round>门店总览</el-button>
            </router-link>
            <router-link to="/dashboard/merchant/feedback">
              <el-button round plain>查看评价</el-button>
            </router-link>
            <router-link to="/dashboard/merchant/media">
              <el-button round plain>管理素材</el-button>
            </router-link>
          </div>
        </div>

        <img class="merchant-home__cover" :src="getCoverImage(selectedShop?.coverImage || selectedShop?.mediaList?.[0]?.url)" :alt="selectedShop?.name" />
      </section>

      <section class="panel-grid">
        <MetricCard
          v-for="item in summaryCards"
          :key="item.label"
          :title="item.label"
          :value="String(item.value)"
          :description="item.note"
        />
      </section>

      <section class="merchant-home__shop-switch">
        <button
          v-for="shop in shops"
          :key="shop.id"
          type="button"
          class="surface merchant-home__shop-chip"
          :class="{ 'is-active': shop.id === selectedShop?.id }"
          @click="selectShop(shop.id)"
        >
          <strong>{{ shop.name }}</strong>
          <span>{{ shop.city || '城市待补充' }}</span>
        </button>
      </section>

      <section class="dashboard-grid-2">
        <div class="surface dashboard-panel">
          <div class="dashboard-panel__head">
            <div>
              <div class="section-eyebrow">Comments</div>
              <h3>最新评论</h3>
              <p>从顾客最新留下的内容里，快速判断门店最近的感受反馈。</p>
            </div>
            <router-link to="/dashboard/merchant/feedback">
              <el-button text>全部评价</el-button>
            </router-link>
          </div>

          <div class="merchant-home__list">
            <article v-for="comment in latestComments" :key="comment.id" class="soft-card merchant-home__comment">
              <div class="merchant-home__comment-head">
                <strong>{{ comment.userVO?.userName || `用户 ${comment.userId}` }}</strong>
                <span>{{ comment.createTime?.slice(0, 10) }}</span>
              </div>
              <p>{{ comment.content }}</p>
            </article>
          </div>

          <el-empty v-if="!latestComments.length && !shopsLoading" description="还没有评论数据" />
        </div>

        <div class="dashboard-stack">
          <div class="surface dashboard-panel">
            <div class="dashboard-panel__head">
              <div>
                <div class="section-eyebrow">Ratings</div>
                <h3>近期评分</h3>
              </div>
            </div>

            <div class="merchant-home__score-card soft-card">
              <span>最近评分均值</span>
              <strong>{{ averageScore }}</strong>
              <p>结合最近评分记录和店铺总评分，方便快速看趋势。</p>
            </div>

            <div v-if="latestRatings.length" class="merchant-home__rating-list">
              <article v-for="rating in latestRatings" :key="rating.id" class="soft-card merchant-home__rating">
                <div>
                  <strong>{{ rating.userVO?.userName || `用户 ${rating.userId}` }}</strong>
                  <span>{{ rating.createTime?.slice(0, 10) }}</span>
                </div>
                <el-rate :model-value="Number(rating.score || 0)" disabled />
              </article>
            </div>
          </div>

          <div class="surface dashboard-panel">
            <div class="dashboard-panel__head">
              <div>
                <div class="section-eyebrow">Actions</div>
                <h3>常用入口</h3>
              </div>
            </div>

            <div class="merchant-home__shortcut-grid">
              <router-link class="soft-card merchant-home__shortcut" to="/dashboard/merchant/shops">
                <strong>门店总览</strong>
                <span>查看自己管理的所有店铺及关键状态。</span>
              </router-link>
              <router-link class="soft-card merchant-home__shortcut" to="/dashboard/merchant/campaigns">
                <strong>活动与券</strong>
                <span>查看门店正在展示的优惠活动与库存。</span>
              </router-link>
              <router-link class="soft-card merchant-home__shortcut" to="/dashboard/merchant/media">
                <strong>素材中心</strong>
                <span>上传门店图和视频，维护详情页素材。</span>
              </router-link>
            </div>
          </div>
        </div>
      </section>
    </template>

    <section v-else class="surface dashboard-panel">
      <div class="section-eyebrow">Merchant home</div>
      <h1 class="dashboard-hero__title">还没有可管理的门店</h1>
      <p class="dashboard-hero__copy">当前账号下没有已绑定的店铺，等门店分配后会在这里出现。</p>
    </section>
  </div>
</template>

<style scoped lang="scss">
.merchant-home__cover {
  width: 100%;
  min-height: 240px;
  border-radius: 28px;
  object-fit: cover;
}

.merchant-home__shop-switch {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 16px;
}

.merchant-home__shop-chip {
  width: 100%;
  padding: 18px 20px;
  border: 1px solid var(--color-line);
  text-align: left;
  cursor: pointer;
  transition:
    transform 0.22s ease,
    border-color 0.22s ease,
    box-shadow 0.22s ease;
}

.merchant-home__shop-chip.is-active,
.merchant-home__shop-chip:hover {
  transform: translateY(-2px);
  border-color: rgba(217, 101, 51, 0.34);
  box-shadow: var(--shadow-soft);
}

.merchant-home__shop-chip strong {
  display: block;
  color: var(--color-title);
}

.merchant-home__shop-chip span {
  display: block;
  margin-top: 8px;
  color: var(--color-body);
  font-size: 13px;
}

.merchant-home__list,
.merchant-home__rating-list,
.merchant-home__shortcut-grid {
  display: grid;
  gap: 16px;
}

.merchant-home__comment,
.merchant-home__score-card,
.merchant-home__rating,
.merchant-home__shortcut {
  padding: 18px;
}

.merchant-home__comment-head,
.merchant-home__rating {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.merchant-home__comment-head strong,
.merchant-home__rating strong,
.merchant-home__shortcut strong {
  color: var(--color-title);
}

.merchant-home__comment-head span,
.merchant-home__rating span,
.merchant-home__shortcut span {
  color: var(--color-body);
  font-size: 13px;
}

.merchant-home__comment p,
.merchant-home__score-card p {
  margin: 12px 0 0;
  color: var(--color-body);
  line-height: 1.76;
}

.merchant-home__score-card span {
  color: var(--color-muted);
  font-size: 12px;
}

.merchant-home__score-card strong {
  display: block;
  margin-top: 8px;
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 34px;
}

.merchant-home__shortcut {
  display: grid;
  gap: 8px;
  text-decoration: none;
}
</style>
