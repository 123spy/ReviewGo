<script setup lang="ts">
import { ArrowLeft, Iphone, Lock, Message, User } from '@element-plus/icons-vue';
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

function goBack() {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/wx/me';
  router.push(redirect);
}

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
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/wx/me';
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
  <div class="wx-app wx-device-page">
    <div class="wx-shell">
      <div class="wx-shell__body">
        <div class="wx-page wx-login-page">
          <button type="button" class="wx-login-back" @click="goBack">
            <el-icon><ArrowLeft /></el-icon>
          </button>

          <section class="wx-card wx-login-hero">
            <span class="wx-pill">Mobile Auth</span>
            <h1>把登录页也收成手机里的单手操作节奏。</h1>
            <p>支持账号密码，也支持手机号加验证码，页面比例和控件尺度都按手机端 H5 重新做了一套。</p>
          </section>

          <section class="wx-card wx-login-panel">
            <div class="wx-login-tabs">
              <button type="button" :class="{ 'is-active': mode === 'phone' }" @click="mode = 'phone'">手机号登录</button>
              <button type="button" :class="{ 'is-active': mode === 'account' }" @click="mode = 'account'">账号登录</button>
            </div>

            <form class="wx-login-form" @submit.prevent="submitLogin">
              <template v-if="mode === 'phone'">
                <label class="wx-login-field">
                  <el-icon><Iphone /></el-icon>
                  <input v-model="phoneForm.userPhone" type="tel" placeholder="请输入手机号" />
                </label>
                <div class="wx-login-code-row">
                  <label class="wx-login-field">
                    <el-icon><Message /></el-icon>
                    <input v-model="phoneForm.code" type="text" placeholder="验证码" />
                  </label>
                  <button type="button" class="wx-login-code" :disabled="!canSendCode" @click="sendCode">
                    {{ countdown ? `${countdown}s` : '发送验证码' }}
                  </button>
                </div>
              </template>

              <template v-else>
                <label class="wx-login-field">
                  <el-icon><User /></el-icon>
                  <input v-model="accountForm.userAccount" type="text" placeholder="请输入账号" />
                </label>
                <label class="wx-login-field">
                  <el-icon><Lock /></el-icon>
                  <input v-model="accountForm.userPassword" type="password" placeholder="请输入密码" />
                </label>
              </template>

              <button type="submit" class="wx-safe-button wx-login-submit" :disabled="submitting">
                {{ submitting ? '登录中...' : '立即登录' }}
              </button>
            </form>
          </section>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.wx-login-page {
  padding-top: 4px;
}

.wx-login-back {
  width: 42px;
  height: 42px;
  border: 0;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.78);
  box-shadow: 0 12px 24px rgba(18, 24, 35, 0.08);
}

.wx-login-hero,
.wx-login-panel {
  padding: 18px;
}

.wx-login-hero {
  background:
    radial-gradient(circle at top left, rgba(255, 132, 67, 0.2), transparent 36%),
    radial-gradient(circle at top right, rgba(53, 120, 255, 0.14), transparent 34%),
    linear-gradient(180deg, #fff7ef 0%, #fff 100%);
}

.wx-login-hero h1 {
  margin: 16px 0 0;
  color: var(--wx-text);
  font-size: 29px;
  line-height: 1.16;
}

.wx-login-hero p {
  margin: 12px 0 0;
  color: var(--wx-text-soft);
  font-size: 14px;
  line-height: 1.75;
}

.wx-login-tabs {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.wx-login-tabs button {
  height: 44px;
  border: 0;
  border-radius: 16px;
  background: #f3f6fb;
  color: var(--wx-text-soft);
  font: inherit;
  font-weight: 700;
}

.wx-login-tabs button.is-active {
  background: linear-gradient(135deg, rgba(255, 107, 53, 0.15), rgba(53, 120, 255, 0.12));
  color: var(--wx-text);
}

.wx-login-form {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.wx-login-field {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
  height: 52px;
  border-radius: 18px;
  background: #f7f9fc;
  border: 1px solid rgba(16, 19, 26, 0.06);
}

.wx-login-field input {
  width: 100%;
  border: 0;
  outline: none;
  background: transparent;
  font: inherit;
}

.wx-login-code-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 110px;
  gap: 10px;
}

.wx-login-code {
  border: 0;
  border-radius: 18px;
  background: #eef4ff;
  color: var(--wx-accent);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
}

.wx-login-code:disabled {
  color: var(--wx-text-muted);
  background: #f3f5f8;
}

.wx-login-submit {
  height: 50px;
  margin-top: 6px;
}
</style>
