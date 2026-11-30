<script setup lang="ts">
import { onMounted } from 'vue';
import { useMerchantConsole } from '@/composables/useMerchantConsole';
import { formatDateTime } from '@/utils/format';

const { shops, selectedShop, comments, ratings, averageScore, refreshAll, selectShop } = useMerchantConsole();

onMounted(refreshAll);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero dashboard-hero--split">
      <div>
        <div class="section-eyebrow">Feedback</div>
        <h1 class="dashboard-hero__title">评价反馈</h1>
        <p class="dashboard-hero__copy">按门店查看顾客评论和评分，把反馈读得更清楚。</p>
      </div>

      <div class="merchant-feedback__score soft-card">
        <span>当前均分</span>
        <strong>{{ averageScore }}</strong>
      </div>
    </section>

    <section class="merchant-feedback__switch">
      <button
        v-for="shop in shops"
        :key="shop.id"
        type="button"
        class="surface merchant-feedback__chip"
        :class="{ 'is-active': selectedShop?.id === shop.id }"
        @click="selectShop(shop.id)"
      >
        {{ shop.name }}
      </button>
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Comments</div>
            <h3>顾客评论</h3>
          </div>
        </div>

        <div v-if="comments.length" class="merchant-feedback__list">
          <article v-for="comment in comments" :key="comment.id" class="soft-card merchant-feedback__comment">
            <div class="merchant-feedback__comment-head">
              <strong>{{ comment.userVO?.userName || `用户 ${comment.userId}` }}</strong>
              <span>{{ formatDateTime(comment.createTime) }}</span>
            </div>
            <p>{{ comment.content }}</p>
          </article>
        </div>

        <el-empty v-else description="还没有评论数据" />
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Ratings</div>
            <h3>顾客评分</h3>
          </div>
        </div>

        <div v-if="ratings.length" class="merchant-feedback__list">
          <article v-for="rating in ratings" :key="rating.id" class="soft-card merchant-feedback__rating">
            <div>
              <strong>{{ rating.userVO?.userName || `用户 ${rating.userId}` }}</strong>
              <span>{{ formatDateTime(rating.createTime) }}</span>
            </div>
            <el-rate :model-value="Number(rating.score || 0)" disabled />
          </article>
        </div>

        <el-empty v-else description="还没有评分数据" />
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.merchant-feedback__score {
  display: grid;
  align-content: center;
  gap: 10px;
  padding: 24px;
}

.merchant-feedback__score span {
  color: var(--color-muted);
  font-size: 12px;
}

.merchant-feedback__score strong {
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 34px;
}

.merchant-feedback__switch {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.merchant-feedback__chip {
  padding: 12px 18px;
  border: 1px solid var(--color-line);
  cursor: pointer;
  font-weight: 600;
}

.merchant-feedback__chip.is-active,
.merchant-feedback__chip:hover {
  border-color: rgba(217, 101, 51, 0.34);
}

.merchant-feedback__list {
  display: grid;
  gap: 14px;
}

.merchant-feedback__comment,
.merchant-feedback__rating {
  padding: 18px;
}

.merchant-feedback__comment-head,
.merchant-feedback__rating {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.merchant-feedback__comment-head strong,
.merchant-feedback__rating strong {
  color: var(--color-title);
}

.merchant-feedback__comment-head span,
.merchant-feedback__rating span {
  color: var(--color-body);
  font-size: 13px;
}

.merchant-feedback__comment p {
  margin: 12px 0 0;
  color: var(--color-body);
  line-height: 1.76;
}
</style>
