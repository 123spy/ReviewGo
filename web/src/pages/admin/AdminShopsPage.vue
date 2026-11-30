<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useAdminConsole } from '@/composables/useAdminConsole';
import { SHOP_AUDIT_STATUS_OPTIONS, SHOP_BUSINESS_STATUS_OPTIONS } from '@/utils/constants';
import { formatNumber } from '@/utils/format';

const { shopsState, loadShops, removeShop } = useAdminConsole();

onMounted(loadShops);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Shops</div>
      <h1 class="dashboard-hero__title">店铺管理</h1>
      <p class="dashboard-hero__copy">检索平台店铺，查看营业和审核状态，并清理无效门店。</p>
    </section>

    <section class="surface dashboard-panel">
      <div class="dashboard-toolbar">
        <el-input v-model="shopsState.query.searchText" placeholder="搜索店铺名称或简介" />
        <el-button round @click="loadShops">刷新</el-button>
      </div>

      <el-table :data="shopsState.list" v-loading="shopsState.loading" empty-text="暂无店铺数据">
        <el-table-column prop="name" label="店铺" min-width="180" />
        <el-table-column prop="city" label="城市" width="100" />
        <el-table-column label="营业状态" width="120">
          <template #default="{ row }"><StatusTag :value="row.businessStatus" :options="SHOP_BUSINESS_STATUS_OPTIONS" /></template>
        </el-table-column>
        <el-table-column label="审核状态" width="120">
          <template #default="{ row }"><StatusTag :value="row.auditStatus" :options="SHOP_AUDIT_STATUS_OPTIONS" /></template>
        </el-table-column>
        <el-table-column label="评分" width="90">
          <template #default="{ row }">{{ row.avgScore || 0 }}</template>
        </el-table-column>
        <el-table-column label="收藏" width="100">
          <template #default="{ row }">{{ formatNumber(row.favoriteCount) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="right">
          <template #default="{ row }"><el-button text type="danger" @click="removeShop(row.id)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>
