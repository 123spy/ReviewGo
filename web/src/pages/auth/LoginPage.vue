<script setup lang="ts">
import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { ElMessage } from 'element-plus';
import AppLogo from '@/components/common/AppLogo.vue';
import { useAuthStore } from '@/stores/auth';

const router = useRouter();
const route = useRoute();
const authStore = useAuthStore();

const form = reactive({
  userAccount: '',
  userPassword: '',
});

const loading = ref(false);

async function handleSubmit() {
  loading.value = true;
  try {
    await authStore.login(form);
    ElMessage.success('登录成功');
    await router.push(String(route.query.redirect || '/dashboard'));
  } finally {
    loading.value = false;
  }
}

function fillDemo(account: string) {
  form.userAccount = account;
  form.userPassword = '123456';
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-page__panel surface">
      <div class="auth-page__intro">
        <AppLogo />
        <h1>登录</h1>
        <p>登录后可以查看收藏、订单、券包和个人主页。</p>
        <div class="auth-page__demo">
          <el-button round @click="fillDemo('zhangsan')">普通用户</el-button>
          <el-button round @click="fillDemo('manager01')">店长账号</el-button>
        </div>
      </div>

      <div class="auth-page__form">
        <el-form label-position="top" @submit.prevent="handleSubmit">
          <el-form-item label="账号">
            <el-input v-model="form.userAccount" size="large" placeholder="请输入账号" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.userPassword" size="large" type="password" show-password placeholder="请输入密码" />
          </el-form-item>
          <el-button type="primary" size="large" round class="auth-page__submit" :loading="loading" @click="handleSubmit">
            登录
          </el-button>
        </el-form>

        <div class="auth-page__bottom">
          还没有账号？
          <router-link to="/register">立即注册</router-link>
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
  width: min(980px, 100%);
  display: grid;
  grid-template-columns: 1fr 0.95fr;
  overflow: hidden;
}

.auth-page__intro {
  padding: 44px;
  background:
    radial-gradient(circle at top left, rgba(255, 179, 71, 0.24), transparent 28%),
    linear-gradient(180deg, #fff8f0 0%, #fff1e5 100%);
}

.auth-page__intro h1 {
  margin: 30px 0 0;
  font-family: var(--font-display);
  font-size: clamp(34px, 4vw, 52px);
  line-height: 1.2;
}

.auth-page__intro p {
  margin: 14px 0 0;
  color: #745f52;
}

.auth-page__demo {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 24px;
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
  color: #e36739;
  text-decoration: none;
}

@media (max-width: 900px) {
  .auth-page__panel {
    grid-template-columns: 1fr;
  }
}
</style>
