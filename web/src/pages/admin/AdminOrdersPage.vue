<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useAdminConsole } from '@/composables/useAdminConsole';
import { ORDER_STATUS_OPTIONS } from '@/utils/constants';
import { formatCurrency, formatDateTime } from '@/utils/format';

const { ordersState, loadOrders, removeOrder } = useAdminConsole();

onMounted(loadOrders);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Orders</div>
      <h1 class="dashboard-hero__title">订单管理</h1>
      <p class="dashboard-hero__copy">按订单号快速检索平台交易，查看支付状态与金额，并处理异常数据。</p>
    </section>

    <section class="surface dashboard-panel">
      <div class="dashboard-toolbar">
        <el-input v-model="ordersState.query.searchText" placeholder="搜索订单号" />
        <el-button round @click="loadOrders">刷新</el-button>
      </div>

      <el-table :data="ordersState.list" v-loading="ordersState.loading" empty-text="暂无订单数据">
        <el-table-column prop="orderNo" label="订单号" min-width="180" />
        <el-table-column label="商品信息" min-width="220">
          <template #default="{ row }">
            <div>
              <strong>{{ row.couponVO?.title }}</strong>
              <p>{{ row.shopVO?.name }}</p>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="用户" width="120">
          <template #default="{ row }">{{ row.userVO?.userName || row.userId }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }"><StatusTag :value="row.status" :options="ORDER_STATUS_OPTIONS" /></template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">{{ formatCurrency(row.payAmount || row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="180">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="right">
          <template #default="{ row }"><el-button text type="danger" @click="removeOrder(row.id)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>
