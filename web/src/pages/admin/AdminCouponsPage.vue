<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useAdminConsole } from '@/composables/useAdminConsole';
import { COUPON_STATUS_OPTIONS, COUPON_TYPE_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime } from '@/utils/format';

const { couponsState, loadCoupons, removeCoupon } = useAdminConsole();

onMounted(loadCoupons);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Coupons</div>
      <h1 class="dashboard-hero__title">券活动管理</h1>
      <p class="dashboard-hero__copy">查看平台当前券活动，核对类型、状态、价格和时间范围。</p>
    </section>

    <section class="surface dashboard-panel">
      <div class="dashboard-toolbar">
        <el-input v-model="couponsState.query.searchText" placeholder="搜索活动标题或说明" />
        <el-button round @click="loadCoupons">刷新</el-button>
      </div>

      <el-table :data="couponsState.list" v-loading="couponsState.loading" empty-text="暂无优惠券数据">
        <el-table-column prop="title" label="活动标题" min-width="200" />
        <el-table-column label="类型" width="110">
          <template #default="{ row }"><StatusTag :value="row.type" :options="COUPON_TYPE_OPTIONS" /></template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusTag :value="row.status" :options="COUPON_STATUS_OPTIONS" /></template>
        </el-table-column>
        <el-table-column label="到手价" width="120">
          <template #default="{ row }">{{ formatCurrency(row.discountPrice) }}</template>
        </el-table-column>
        <el-table-column prop="stock" label="库存" width="90" />
        <el-table-column label="结束时间" min-width="170">
          <template #default="{ row }">{{ formatDateTime(row.availableEndTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="right">
          <template #default="{ row }"><el-button text type="danger" @click="removeCoupon(row.id)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>
