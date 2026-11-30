import { computed, ref } from 'vue';
import { defineStore } from 'pinia';
import { authApi } from '@/api/services';
import type { LoginRequest, PhoneLoginRequest, RegisterRequest, UserVO } from '@/types/models';

export const useAuthStore = defineStore('auth', () => {
  const currentUser = ref<UserVO | null>(null);
  const initialized = ref(false);
  const loading = ref(false);

  const isLoggedIn = computed(() => Boolean(currentUser.value?.id));
  const isAdmin = computed(() => currentUser.value?.userRole === 'admin');
  const isManager = computed(() => currentUser.value?.userRole === 'manager');

  async function loadCurrentUser() {
    try {
      currentUser.value = await authApi.getCurrentUser();
    } catch {
      currentUser.value = null;
    } finally {
      initialized.value = true;
    }
    return currentUser.value;
  }

  async function login(payload: LoginRequest) {
    loading.value = true;
    try {
      currentUser.value = await authApi.login(payload);
      initialized.value = true;
      return currentUser.value;
    } finally {
      loading.value = false;
    }
  }

  async function loginByPhone(payload: PhoneLoginRequest) {
    loading.value = true;
    try {
      currentUser.value = await authApi.loginByPhone(payload);
      initialized.value = true;
      return currentUser.value;
    } finally {
      loading.value = false;
    }
  }

  async function register(payload: RegisterRequest) {
    loading.value = true;
    try {
      return await authApi.register(payload);
    } finally {
      loading.value = false;
    }
  }

  async function logout() {
    await authApi.logout();
    currentUser.value = null;
  }

  async function refresh() {
    return loadCurrentUser();
  }

  async function updateProfile(payload: Partial<UserVO>) {
    await authApi.updateProfile(payload);
    await refresh();
  }

  return {
    currentUser,
    initialized,
    loading,
    isLoggedIn,
    isAdmin,
    isManager,
    loadCurrentUser,
    login,
    loginByPhone,
    register,
    logout,
    refresh,
    updateProfile,
  };
});
