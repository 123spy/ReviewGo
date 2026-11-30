<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useAdminConsole } from '@/composables/useAdminConsole';
import { COMMENT_STATUS_OPTIONS, USER_COUPON_STATUS_OPTIONS } from '@/utils/constants';
import { formatDateTime } from '@/utils/format';

const { opsState, loadOps, removeCategory, removeComment, removeRating, removeUserCoupon } = useAdminConsole();

onMounted(loadOps);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Operations</div>
      <h1 class="dashboard-hero__title">运营数据</h1>
      <p class="dashboard-hero__copy">分类、评论、评分和用户券都集中放在这里，便于巡检与清理。</p>
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Categories</div>
            <h3>分类</h3>
          </div>
          <el-button text @click="loadOps">刷新</el-button>
        </div>
        <el-table :data="opsState.categories" v-loading="opsState.loading" empty-text="暂无分类数据">
          <el-table-column prop="name" label="名称" />
          <el-table-column prop="sort" label="排序" width="90" />
          <el-table-column width="100" align="right">
            <template #default="{ row }"><el-button text type="danger" @click="removeCategory(row.id)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Comments</div>
            <h3>评论</h3>
          </div>
        </div>
        <el-table :data="opsState.comments" v-loading="opsState.loading" empty-text="暂无评论数据">
          <el-table-column label="用户" width="120">
            <template #default="{ row }">{{ row.userVO?.userName || row.userId }}</template>
          </el-table-column>
          <el-table-column prop="content" label="内容" min-width="220" show-overflow-tooltip />
          <el-table-column label="状态" width="110">
            <template #default="{ row }"><StatusTag :value="row.status" :options="COMMENT_STATUS_OPTIONS" /></template>
          </el-table-column>
          <el-table-column width="100" align="right">
            <template #default="{ row }"><el-button text type="danger" @click="removeComment(row.id)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Ratings</div>
            <h3>评分</h3>
          </div>
        </div>
        <el-table :data="opsState.ratings" v-loading="opsState.loading" empty-text="暂无评分数据">
          <el-table-column label="用户" width="120">
            <template #default="{ row }">{{ row.userVO?.userName || row.userId }}</template>
          </el-table-column>
          <el-table-column label="店铺" min-width="180">
            <template #default="{ row }">{{ row.shopVO?.name || row.shopId }}</template>
          </el-table-column>
          <el-table-column prop="score" label="分数" width="80" />
          <el-table-column width="100" align="right">
            <template #default="{ row }"><el-button text type="danger" @click="removeRating(row.id)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">User coupons</div>
            <h3>用户券</h3>
          </div>
        </div>
        <el-table :data="opsState.userCoupons" v-loading="opsState.loading" empty-text="暂无用户券数据">
          <el-table-column prop="code" label="券码" min-width="160" />
          <el-table-column label="状态" width="110">
            <template #default="{ row }"><StatusTag :value="row.status" :options="USER_COUPON_STATUS_OPTIONS" /></template>
          </el-table-column>
          <el-table-column label="到期时间" min-width="160">
            <template #default="{ row }">{{ formatDateTime(row.expireTime) }}</template>
          </el-table-column>
          <el-table-column width="100" align="right">
            <template #default="{ row }"><el-button text type="danger" @click="removeUserCoupon(row.id)">删除</el-button></template>
          </el-table-column>
        </el-table>
      </div>
    </section>
  </div>
</template>
