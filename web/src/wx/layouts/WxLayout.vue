<script setup lang="ts">
import { computed } from 'vue';
import { useRoute } from 'vue-router';
import WxTabBar from '@/wx/components/WxTabBar.vue';

const route = useRoute();
const showTabBar = computed(() => !route.meta.hideWxTab);
</script>

<template>
  <div class="wx-app wx-device-page">
    <div class="wx-shell">
      <div class="wx-shell__body">
        <router-view />
      </div>
      <WxTabBar v-if="showTabBar" />
    </div>
  </div>
</template>
