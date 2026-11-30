<script setup lang="ts">
import { onMounted } from 'vue';
import StatusTag from '@/components/business/StatusTag.vue';
import { useAdminConsole } from '@/composables/useAdminConsole';
import { USER_STATUS_OPTIONS } from '@/utils/constants';
import { formatDateTime } from '@/utils/format';

const { usersState, loadUsers, removeUser } = useAdminConsole();

onMounted(loadUsers);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero">
      <div class="section-eyebrow">Users</div>
      <h1 class="dashboard-hero__title">用户管理</h1>
      <p class="dashboard-hero__copy">集中检索用户账号、查看状态，并对无效账号做清理。</p>
    </section>

    <section class="surface dashboard-panel">
      <div class="dashboard-toolbar">
        <el-input v-model="usersState.query.searchText" placeholder="搜索昵称或账号" />
        <el-button round @click="loadUsers">刷新</el-button>
      </div>

      <el-table :data="usersState.list" v-loading="usersState.loading" empty-text="暂无用户数据">
        <el-table-column prop="userName" label="昵称" min-width="140" />
        <el-table-column prop="userAccount" label="账号" min-width="140" />
        <el-table-column prop="userPhone" label="手机号" min-width="140" />
        <el-table-column prop="userRole" label="角色" width="100" />
        <el-table-column label="状态" width="120">
          <template #default="{ row }"><StatusTag :value="row.status" :options="USER_STATUS_OPTIONS" /></template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="180">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="right">
          <template #default="{ row }"><el-button text type="danger" @click="removeUser(row.id)">删除</el-button></template>
        </el-table-column>
      </el-table>
    </section>
  </div>
</template>
