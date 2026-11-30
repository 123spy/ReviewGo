<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import AppLogo from '@/components/common/AppLogo.vue';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const authStore = useAuthStore();

const form = reactive({
  userAccount: '',
  userPassword: '',
});

const loading = ref(false);

async function handleSubmit() {
  loading.value = true;
  try {
    await authStore.register(form);
    ElMessage.success('注册成功');
    await router.push('/login');
  } finally {
    loading.value = false;
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-page__panel surface">
      <div class="auth-page__intro">
        <AppLogo />
        <h1>注册</h1>
        <p>创建账号后即可收藏店铺、领取优惠券，并在个人页里管理自己的消费记录。</p>
      </div>

      <div class="auth-page__form">
        <el-form label-position="top" @submit.prevent="handleSubmit">
          <el-form-item label="账号">
            <el-input v-model="form.userAccount" size="large" placeholder="建议不少于 6 位" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.userPassword" size="large" type="password" show-password placeholder="请输入密码" />
          </el-form-item>
          <el-button type="primary" size="large" round class="auth-page__submit" :loading="loading" @click="handleSubmit">
            创建账号
          </el-button>
        </el-form>

        <div class="auth-page__bottom">
          已有账号？
          <router-link to="/login">去登录</router-link>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.auth-page {
  min-height: calc(100vh - 84px);
  display: grid;
  place-items: center;
  padding: 48px 16px;
}

.auth-page__panel {
  width: min(920px, 100%);
  display: grid;
  grid-template-columns: 1fr 0.95fr;
  overflow: hidden;
}

.auth-page__intro {
  padding: 44px;
  background:
    radial-gradient(circle at top left, rgba(27, 138, 122, 0.18), transparent 28%),
    linear-gradient(180deg, #f7fffc 0%, #eef7f4 100%);
}

.auth-page__intro h1 {
  margin: 30px 0 0;
  font-family: var(--font-display);
  font-size: clamp(32px, 4vw, 48px);
  line-height: 1.2;
}

.auth-page__intro p {
  margin: 14px 0 0;
  color: #617b74;
}

.auth-page__form {
  padding: 44px;
  background: rgba(255, 255, 255, 0.88);
}

.auth-page__submit {
  width: 100%;
  margin-top: 8px;
}

.auth-page__bottom {
  margin-top: 18px;
  color: #7f6b5e;
}

.auth-page__bottom a {
  color: #1b8a7a;
  text-decoration: none;
}

@media (max-width: 900px) {
  .auth-page__panel {
    grid-template-columns: 1fr;
  }
}
</style>
