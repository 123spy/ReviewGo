<script setup lang="ts">
import { computed } from 'vue';
import { EditPen } from '@element-plus/icons-vue';
import { useUserWorkspace } from '@/composables/useUserWorkspace';

const { authStore, profileSaving, profileForm, handleSaveProfile, handleAvatarChange } = useUserWorkspace();

const accountCreated = computed(() => authStore.currentUser?.createTime || authStore.currentUser?.updateTime);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero dashboard-hero--split">
      <div>
        <div class="section-eyebrow">Profile</div>
        <h1 class="dashboard-hero__title">资料设置</h1>
        <p class="dashboard-hero__copy">更新头像、昵称和联系方式，让你的个人页更完整。</p>
        <div class="dashboard-meta">
          <span>账号 {{ authStore.currentUser?.userAccount }}</span>
          <span>加入时间 {{ accountCreated || '未记录' }}</span>
        </div>
      </div>

      <div class="settings-page__hero-card soft-card">
        <el-avatar :size="92" :src="profileForm.avatar">
          {{ authStore.currentUser?.userName?.slice(0, 1) }}
        </el-avatar>
        <strong>{{ authStore.currentUser?.userName || authStore.currentUser?.userAccount }}</strong>
        <span>{{ profileForm.userProfile || '写一点自己的口味偏好，方便在个人页展示。' }}</span>
      </div>
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Avatar</div>
            <h3>头像与展示信息</h3>
          </div>
        </div>

        <div class="settings-page__avatar-panel soft-card">
          <el-avatar :size="120" :src="profileForm.avatar">
            {{ authStore.currentUser?.userName?.slice(0, 1) }}
          </el-avatar>
          <div>
            <strong>{{ authStore.currentUser?.userName || authStore.currentUser?.userAccount }}</strong>
            <p>{{ authStore.currentUser?.userPhone || '还没有设置手机号' }}</p>
          </div>
          <el-upload :show-file-list="false" :auto-upload="false" :on-change="handleAvatarChange">
            <el-button round plain :icon="EditPen" :loading="profileSaving">更换头像</el-button>
          </el-upload>
        </div>
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Edit</div>
            <h3>编辑资料</h3>
          </div>
        </div>

        <el-form label-position="top">
          <el-form-item label="昵称">
            <el-input v-model="profileForm.userName" placeholder="请输入昵称" />
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="profileForm.userPhone" placeholder="请输入手机号" />
          </el-form-item>
          <el-form-item label="个人简介">
            <el-input
              v-model="profileForm.userProfile"
              type="textarea"
              :rows="6"
              maxlength="500"
              show-word-limit
              placeholder="告诉大家你喜欢什么样的店和什么样的用餐体验"
            />
          </el-form-item>
          <el-button type="primary" round :loading="profileSaving" @click="handleSaveProfile">保存资料</el-button>
        </el-form>
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.settings-page__hero-card,
.settings-page__avatar-panel {
  display: grid;
  place-items: center;
  gap: 14px;
  padding: 24px;
  text-align: center;
}

.settings-page__hero-card strong,
.settings-page__avatar-panel strong {
  color: var(--color-title);
  font-size: 22px;
}

.settings-page__hero-card span,
.settings-page__avatar-panel p {
  margin: 0;
  color: var(--color-body);
  line-height: 1.8;
}
</style>
