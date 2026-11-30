<script setup lang="ts">
import { Iphone, Lock, Message, User } from '@element-plus/icons-vue';
import { computed, onBeforeUnmount, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { authApi } from '@/api/services';
import { useAuthStore } from '@/stores/auth';

type LoginMode = 'account' | 'phone';

const router = useRouter();
const route = useRoute();
const authStore = useAuthStore();

const mode = ref<LoginMode>('phone');
const countdown = ref(0);
const submitting = ref(false);
let timer: number | null = null;

const accountForm = reactive({
  userAccount: '',
  userPassword: '',
});

const phoneForm = reactive({
  userPhone: '',
  code: '',
});

const canSendCode = computed(() => countdown.value === 0 && /^1[3-9]\d{9}$/.test(phoneForm.userPhone));

function startCountdown() {
  countdown.value = 60;
  timer = window.setInterval(() => {
    countdown.value -= 1;
    if (countdown.value <= 0 && timer) {
      clearInterval(timer);
      timer = null;
    }
  }, 1000);
}

async function sendCode() {
  if (!canSendCode.value) {
    return;
  }
  await authApi.sendSmsCode(phoneForm.userPhone);
  startCountdown();
}

async function submitLogin() {
  submitting.value = true;
  try {
    if (mode.value === 'account') {
      await authStore.login(accountForm);
    } else {
      await authStore.loginByPhone(phoneForm);
    }
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/me';
    router.push(redirect);
  } finally {
    submitting.value = false;
  }
}

onBeforeUnmount(() => {
  if (timer) {
    clearInterval(timer);
  }
});
</script>

<template>
  <div class="h5-page h5-login-page">
    <section class="h5-login-hero">
      <span class="h5-pill">Account Access</span>
      <h1>登录后继续管理收藏、订单和优惠券。</h1>
      <p>
        这次我把它收成了正常网页该有的登录页样子。
        左侧讲清楚价值，右侧专心输入账号或验证码，不再像一块没铺满的灰白面板。
      </p>

      <div class="h5-login-hero__stats">
        <article>
          <strong>手机号验证码</strong>
          <span>适合首次进入或临时登录，少记一个密码。</span>
        </article>
        <article>
          <strong>账号密码</strong>
          <span>适合日常高频使用，直接进入你的个人中心。</span>
        </article>
        <article>
          <strong>登录后可用</strong>
          <span>收藏店铺、查看订单、管理券包、继续浏览历史记录。</span>
        </article>
      </div>
    </section>

    <section class="h5-login-card h5-card">
      <div class="h5-login-card__top">
        <div>
          <span class="h5-login-card__eyebrow">欢迎回来</span>
          <h2>{{ mode === 'phone' ? '手机号登录' : '账号登录' }}</h2>
          <p>{{ mode === 'phone' ? '输入手机号并获取验证码即可登录。' : '使用账号和密码直接进入个人中心。' }}</p>
        </div>
      </div>

      <div class="h5-login-tabs">
        <button type="button" :class="{ 'is-active': mode === 'phone' }" @click="mode = 'phone'">手机号登录</button>
        <button type="button" :class="{ 'is-active': mode === 'account' }" @click="mode = 'account'">账号登录</button>
      </div>

      <form class="h5-login-form" @submit.prevent="submitLogin">
        <template v-if="mode === 'phone'">
          <label class="h5-login-field">
            <span class="h5-login-field__icon">
              <el-icon><Iphone /></el-icon>
            </span>
            <span class="h5-login-field__body">
              <small>手机号</small>
              <input v-model="phoneForm.userPhone" type="tel" placeholder="请输入 11 位手机号" />
            </span>
          </label>

          <div class="h5-login-code-row">
            <label class="h5-login-field">
              <span class="h5-login-field__icon">
                <el-icon><Message /></el-icon>
              </span>
              <span class="h5-login-field__body">
                <small>验证码</small>
                <input v-model="phoneForm.code" type="text" placeholder="请输入短信验证码" />
              </span>
            </label>
            <button type="button" class="h5-secondary-button h5-login-code" :disabled="!canSendCode" @click="sendCode">
              {{ countdown ? `${countdown}s` : '发送验证码' }}
            </button>
          </div>
        </template>

        <template v-else>
          <label class="h5-login-field">
            <span class="h5-login-field__icon">
              <el-icon><User /></el-icon>
            </span>
            <span class="h5-login-field__body">
              <small>账号</small>
              <input v-model="accountForm.userAccount" type="text" placeholder="请输入账号" />
            </span>
          </label>

          <label class="h5-login-field">
            <span class="h5-login-field__icon">
              <el-icon><Lock /></el-icon>
            </span>
            <span class="h5-login-field__body">
              <small>密码</small>
              <input v-model="accountForm.userPassword" type="password" placeholder="请输入密码" />
            </span>
          </label>
        </template>

        <button type="submit" class="h5-primary-button h5-login-submit" :disabled="submitting">
          {{ submitting ? '登录中...' : '立即登录' }}
        </button>
      </form>

      <div class="h5-login-card__footer">
        <span>还没有账号？</span>
        <strong>先用手机号验证码登录也可以开始使用。</strong>
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.h5-login-page {
  display: grid;
  grid-template-columns: minmax(0, 1.05fr) minmax(420px, 480px);
  gap: 28px;
  align-items: stretch;
  min-height: calc(100vh - 180px);
}

.h5-login-hero,
.h5-login-card {
  min-height: 680px;
}

.h5-login-hero {
  display: grid;
  align-content: center;
  padding: 24px 12px 24px 0;
}

.h5-login-hero h1 {
  max-width: 760px;
  margin: 18px 0 0;
  color: var(--h5-text);
  font-family: 'Outfit', 'Noto Sans SC', sans-serif;
  font-size: 54px;
  line-height: 1.02;
  letter-spacing: -0.06em;
}

.h5-login-hero p {
  max-width: 640px;
  margin: 20px 0 0;
  color: var(--h5-text-soft);
  font-size: 16px;
  line-height: 1.9;
}

.h5-login-hero__stats {
  display: grid;
  gap: 14px;
  margin-top: 30px;
}

.h5-login-hero__stats article {
  padding: 18px 20px;
  border: 1px solid rgba(24, 32, 45, 0.06);
  border-radius: 22px;
  background: rgba(255, 255, 255, 0.72);
  box-shadow: 0 14px 34px rgba(22, 30, 42, 0.06);
}

.h5-login-hero__stats strong {
  display: block;
  color: var(--h5-text);
  font-size: 18px;
  font-weight: 800;
}

.h5-login-hero__stats span {
  display: block;
  margin-top: 8px;
  color: var(--h5-text-muted);
  font-size: 14px;
  line-height: 1.7;
}

.h5-login-card {
  padding: 28px;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.98) 0%, rgba(248, 250, 255, 0.98) 100%);
}

.h5-login-card__top {
  margin-bottom: 18px;
}

.h5-login-card__eyebrow {
  color: var(--h5-accent);
  font-size: 13px;
  font-weight: 800;
}

.h5-login-card h2 {
  margin: 10px 0 0;
  color: var(--h5-text);
  font-size: 32px;
  font-weight: 800;
}

.h5-login-card p {
  margin: 8px 0 0;
  color: var(--h5-text-soft);
  font-size: 14px;
  line-height: 1.75;
}

.h5-login-tabs {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  padding: 8px;
  border-radius: 20px;
  background: #eef3fb;
}

.h5-login-tabs button {
  height: 50px;
  border: 0;
  border-radius: 14px;
  background: transparent;
  color: var(--h5-text-soft);
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;
  transition: 180ms ease;
}

.h5-login-tabs button.is-active {
  background: #fff;
  color: var(--h5-text);
  box-shadow: 0 10px 24px rgba(35, 43, 56, 0.08);
}

.h5-login-form {
  display: grid;
  gap: 14px;
  margin-top: 22px;
}

.h5-login-field {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 0 16px;
  border: 1px solid rgba(24, 32, 45, 0.08);
  border-radius: 20px;
  background: #fff;
  min-height: 76px;
}

.h5-login-field__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 42px;
  height: 42px;
  border-radius: 14px;
  background: rgba(47, 118, 255, 0.08);
  color: var(--h5-accent);
}

.h5-login-field__body {
  display: grid;
  flex: 1;
  gap: 6px;
}

.h5-login-field__body small {
  color: var(--h5-text-muted);
  font-size: 12px;
  font-weight: 700;
}

.h5-login-field input {
  width: 100%;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--h5-text);
  font-size: 16px;
}

.h5-login-code-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 148px;
  gap: 12px;
}

.h5-login-code {
  min-height: 76px;
  cursor: pointer;
}

.h5-login-submit {
  height: 56px;
  margin-top: 4px;
  font-size: 16px;
}

.h5-login-card__footer {
  margin-top: 18px;
  padding-top: 18px;
  border-top: 1px solid rgba(24, 32, 45, 0.08);
  color: var(--h5-text-muted);
  font-size: 14px;
}

.h5-login-card__footer strong {
  display: block;
  margin-top: 6px;
  color: var(--h5-text);
  font-weight: 700;
}

@media (max-width: 1100px) {
  .h5-login-page {
    grid-template-columns: 1fr;
  }

  .h5-login-hero,
  .h5-login-card {
    min-height: auto;
  }

  .h5-login-hero {
    padding-right: 0;
  }
}

@media (max-width: 640px) {
  .h5-login-hero h1 {
    font-size: 38px;
  }

  .h5-login-card {
    padding: 20px;
  }

  .h5-login-card h2 {
    font-size: 26px;
  }

  .h5-login-code-row {
    grid-template-columns: 1fr;
  }
}
</style>
