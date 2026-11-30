<script setup lang="ts">
import { Search } from '@element-plus/icons-vue';
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { commonApi, shopApi } from '@/api/services';
import type { CategoryVO, ShopVO } from '@/types/models';
import WxSectionHeader from '@/wx/components/WxSectionHeader.vue';
import WxShopCard from '@/wx/components/WxShopCard.vue';

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const categories = ref<CategoryVO[]>([]);
const shops = ref<ShopVO[]>([]);
const pagination = reactive({
  current: 1,
  pageSize: 8,
  total: 0,
});
const filters = reactive({
  keyword: '',
  categoryId: '',
});

const activeCategory = computed(() => filters.categoryId || '');
const hasMore = computed(() => shops.value.length < pagination.total);

async function loadCategories() {
  categories.value = await commonApi.getCategories();
}

async function loadShops(reset = true) {
  loading.value = true;
  try {
    const page = reset ? 1 : pagination.current + 1;
    const payload: Record<string, unknown> = {
      current: page,
      pageSize: pagination.pageSize,
      businessStatus: 1,
      auditStatus: 1,
      sortField: 'id',
      sortOrder: 'descend',
    };
    if (filters.keyword.trim()) {
      payload.searchText = filters.keyword.trim();
    }
    if (filters.categoryId) {
      payload.categoryId = Number(filters.categoryId);
    }

    const result = await shopApi.listShops(payload);
    pagination.current = page;
    pagination.total = result.total;
    shops.value = reset ? result.records : [...shops.value, ...result.records];
  } finally {
    loading.value = false;
  }
}

function syncFromRoute() {
  filters.keyword = String(route.query.keyword ?? '');
  filters.categoryId = String(route.query.categoryId ?? '');
}

function applyFilters() {
  const query: Record<string, string> = {};
  if (filters.keyword.trim()) {
    query.keyword = filters.keyword.trim();
  }
  if (filters.categoryId) {
    query.categoryId = filters.categoryId;
  }
  router.replace({ name: 'wx-discover', query });
}

function selectCategory(value = '') {
  filters.categoryId = value;
  applyFilters();
}

watch(
  () => route.query,
  () => {
    syncFromRoute();
    loadShops(true);
  },
  { deep: true },
);

onMounted(async () => {
  syncFromRoute();
  await Promise.all([loadCategories(), loadShops(true)]);
});
</script>

<template>
  <div class="wx-page">
    <section class="wx-card wx-discover-search">
      <div class="wx-discover-search__row">
        <label class="wx-discover-search__input">
          <el-icon><Search /></el-icon>
          <input v-model="filters.keyword" type="text" placeholder="搜索店铺、地址、关键词" @keyup.enter="applyFilters" />
        </label>
        <button type="button" class="wx-safe-button wx-discover-search__button" @click="applyFilters">查找</button>
      </div>
      <div class="wx-scroll-x">
        <button type="button" class="wx-discover-chip" :class="{ 'is-active': activeCategory === '' }" @click="selectCategory('')">
          全部
        </button>
        <button
          v-for="category in categories"
          :key="category.id"
          type="button"
          class="wx-discover-chip"
          :class="{ 'is-active': activeCategory === String(category.id) }"
          @click="selectCategory(String(category.id))"
        >
          {{ category.name }}
        </button>
      </div>
    </section>

    <section class="wx-card wx-discover-section">
      <WxSectionHeader
        title="发现店铺"
        :caption="filters.keyword || filters.categoryId ? '结果已经按当前筛选重新排列。' : '像刷卡片一样查看附近和热门店铺。'"
      />
      <div v-if="shops.length" class="wx-discover-list">
        <WxShopCard v-for="shop in shops" :key="shop.id" :shop="shop" />
      </div>
      <div v-else-if="!loading" class="wx-empty">
        没找到匹配的店铺，换个关键词或者切回“全部”再试试。
      </div>
      <button v-if="hasMore" type="button" class="wx-discover-loadmore" :disabled="loading" @click="loadShops(false)">
        {{ loading ? '加载中...' : '继续浏览更多店铺' }}
      </button>
    </section>
  </div>
</template>

<style scoped lang="scss">
.wx-discover-search,
.wx-discover-section {
  padding: 18px;
}

.wx-discover-search {
  position: sticky;
  top: 0;
  z-index: 2;
}

.wx-discover-search__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 82px;
  gap: 10px;
}

.wx-discover-search__input {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
  border-radius: 18px;
  background: #f7f9fc;
  border: 1px solid rgba(16, 19, 26, 0.06);
}

.wx-discover-search__input input {
  width: 100%;
  height: 48px;
  border: 0;
  outline: none;
  background: transparent;
  font: inherit;
}

.wx-discover-search__button {
  height: 48px;
}

.wx-scroll-x {
  margin-top: 14px;
}

.wx-discover-chip {
  padding: 10px 14px;
  border: 0;
  border-radius: 999px;
  background: #f2f5fb;
  color: var(--wx-text-soft);
  font: inherit;
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
}

.wx-discover-chip.is-active {
  background: linear-gradient(135deg, rgba(255, 107, 53, 0.18), rgba(53, 120, 255, 0.14));
  color: var(--wx-text);
}

.wx-discover-list {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}

.wx-discover-loadmore {
  width: 100%;
  margin-top: 16px;
  padding: 14px 16px;
  border: 0;
  border-radius: 18px;
  background: #edf3ff;
  color: var(--wx-accent);
  font: inherit;
  font-size: 14px;
  font-weight: 700;
}
</style>
