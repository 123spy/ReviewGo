<script setup lang="ts">
import { Search } from '@element-plus/icons-vue';
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { commonApi, shopApi } from '@/api/services';
import type { CategoryVO, ShopVO } from '@/types/models';
import H5SectionHeader from '@/components/H5SectionHeader.vue';
import H5ShopCard from '@/components/H5ShopCard.vue';

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const categories = ref<CategoryVO[]>([]);
const shops = ref<ShopVO[]>([]);
const pagination = reactive({
  current: 1,
  pageSize: 9,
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
  router.replace({ name: 'discover', query });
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
  <div class="h5-page h5-discover-page">
    <section class="h5-card h5-discover-toolbar">
      <div class="h5-discover-toolbar__header">
        <H5SectionHeader
          title="发现店铺"
          :caption="filters.keyword || filters.categoryId ? '结果已按当前筛选重新排列。' : '从分类、关键词和人气里快速找到想去的店。'"
        />
      </div>
      <div class="h5-discover-toolbar__controls">
        <label class="h5-discover-toolbar__search">
          <el-icon><Search /></el-icon>
          <input v-model="filters.keyword" type="text" placeholder="搜索店铺、地址或关键词" @keyup.enter="applyFilters" />
        </label>
        <button type="button" class="h5-primary-button h5-discover-toolbar__button" @click="applyFilters">搜索</button>
      </div>
      <div class="h5-scroll-x">
        <button type="button" class="h5-discover-chip" :class="{ 'is-active': activeCategory === '' }" @click="selectCategory('')">
          全部
        </button>
        <button
          v-for="category in categories"
          :key="category.id"
          type="button"
          class="h5-discover-chip"
          :class="{ 'is-active': activeCategory === String(category.id) }"
          @click="selectCategory(String(category.id))"
        >
          {{ category.name }}
        </button>
      </div>
    </section>

    <section class="h5-discover-results">
      <div v-if="shops.length" class="h5-discover-grid">
        <H5ShopCard v-for="shop in shops" :key="shop.id" :shop="shop" />
      </div>
      <div v-else-if="!loading" class="h5-card h5-empty">没有找到匹配的店铺，换个关键词或者切回全部试试。</div>
      <button v-if="hasMore" type="button" class="h5-discover-loadmore" :disabled="loading" @click="loadShops(false)">
        {{ loading ? '加载中...' : '继续加载更多店铺' }}
      </button>
    </section>
  </div>
</template>

<style scoped lang="scss">
.h5-discover-toolbar {
  padding: 28px;
}

.h5-discover-toolbar__controls {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 120px;
  gap: 12px;
  margin-top: 22px;
}

.h5-discover-toolbar__search {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  border: 1px solid rgba(24, 32, 45, 0.06);
  border-radius: 18px;
  background: #f7f9fc;
}

.h5-discover-toolbar__search input {
  width: 100%;
  height: 54px;
  border: 0;
  outline: none;
  background: transparent;
}

.h5-discover-toolbar__button {
  height: 54px;
}

.h5-scroll-x {
  margin-top: 18px;
}

.h5-discover-chip {
  padding: 11px 16px;
  border: 0;
  border-radius: 999px;
  background: #eef3f8;
  color: var(--h5-text-soft);
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
}

.h5-discover-chip.is-active {
  background: linear-gradient(135deg, rgba(255, 111, 60, 0.18), rgba(47, 118, 255, 0.14));
  color: var(--h5-text);
}

.h5-discover-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.h5-discover-loadmore {
  display: block;
  width: min(360px, 100%);
  margin: 28px auto 0;
  padding: 15px 18px;
  border: 0;
  border-radius: 18px;
  background: #eaf1ff;
  color: var(--h5-accent);
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;
}

@media (max-width: 1100px) {
  .h5-discover-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .h5-discover-toolbar {
    padding: 20px;
  }

  .h5-discover-toolbar__controls,
  .h5-discover-grid {
    grid-template-columns: 1fr;
  }
}
</style>
