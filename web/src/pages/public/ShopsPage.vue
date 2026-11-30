<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import ShopCard from '@/components/business/ShopCard.vue';
import { commonApi, shopApi } from '@/api/services';
import type { CategoryVO, ShopVO } from '@/types/models';
import { CITY_OPTIONS, SHOP_SORT_OPTIONS } from '@/utils/constants';
import { formatNumber } from '@/utils/format';

const route = useRoute();
const router = useRouter();

const loading = ref(false);
const categories = ref<CategoryVO[]>([]);
const shops = ref<ShopVO[]>([]);
const total = ref(0);

const filters = reactive({
  searchText: '',
  city: '',
  categoryId: undefined as number | undefined,
  sortKey: 0,
  current: 1,
  pageSize: 12,
});

const activeSort = computed(() => SHOP_SORT_OPTIONS[filters.sortKey]?.value || SHOP_SORT_OPTIONS[0].value);

async function loadCategories() {
  categories.value = await commonApi.getCategories();
}

async function loadShops() {
  loading.value = true;
  try {
    const result = await shopApi.listShops({
      current: filters.current,
      pageSize: filters.pageSize,
      searchText: filters.searchText || undefined,
      city: filters.city || undefined,
      categoryId: filters.categoryId,
      businessStatus: 1,
      auditStatus: 1,
      ...activeSort.value,
    });
    shops.value = result.records;
    total.value = result.total;
  } finally {
    loading.value = false;
  }
}

function hydrateFiltersFromRoute() {
  filters.searchText = typeof route.query.keyword === 'string' ? route.query.keyword : '';
  filters.city = typeof route.query.city === 'string' ? route.query.city : '';
  filters.categoryId = typeof route.query.categoryId === 'string' ? Number(route.query.categoryId) : undefined;
}

function syncRoute() {
  const query: Record<string, string> = {};
  if (filters.searchText.trim()) {
    query.keyword = filters.searchText.trim();
  }
  if (filters.city) {
    query.city = filters.city;
  }
  if (filters.categoryId) {
    query.categoryId = String(filters.categoryId);
  }
  router.replace({ name: 'shops', query });
}

function applyFilters() {
  filters.current = 1;
  syncRoute();
  loadShops();
}

function resetFilters() {
  filters.searchText = '';
  filters.city = '';
  filters.categoryId = undefined;
  filters.sortKey = 0;
  filters.current = 1;
  syncRoute();
  loadShops();
}

function handlePageChange(page: number) {
  filters.current = page;
  loadShops();
}

onMounted(async () => {
  await loadCategories();
  hydrateFiltersFromRoute();
  await loadShops();
});
</script>

<template>
  <div class="container shops-page">
    <section class="shops-page__hero surface">
      <div class="shops-page__hero-top">
        <div>
          <h1 class="section-title">找店</h1>
          <p class="section-copy">按城市、分类和排序方式缩小范围，先把可能会去的店筛出来。</p>
        </div>
        <div class="shops-page__result">
          <strong>{{ formatNumber(total) }}</strong>
          <span>当前结果</span>
        </div>
      </div>

      <div class="shops-page__search">
        <el-input v-model="filters.searchText" size="large" placeholder="搜索店名、地址或想吃的类型" @keyup.enter="applyFilters" />
        <el-select v-model="filters.sortKey" size="large">
          <el-option v-for="(item, index) in SHOP_SORT_OPTIONS" :key="item.label" :label="item.label" :value="index" />
        </el-select>
        <el-button type="primary" size="large" round @click="applyFilters">开始筛选</el-button>
      </div>

      <div class="shops-page__filters">
        <div class="shops-page__row">
          <span class="shops-page__label">城市</span>
          <div class="shops-page__chips">
            <button
              v-for="city in CITY_OPTIONS"
              :key="city"
              type="button"
              class="shops-page__chip"
              :class="{ 'is-active': filters.city === city }"
              @click="filters.city = filters.city === city ? '' : city; applyFilters()"
            >
              {{ city }}
            </button>
          </div>
        </div>

        <div class="shops-page__row">
          <span class="shops-page__label">分类</span>
          <div class="shops-page__chips">
            <button type="button" class="shops-page__chip" :class="{ 'is-active': !filters.categoryId }" @click="filters.categoryId = undefined; applyFilters()">
              全部
            </button>
            <button
              v-for="category in categories"
              :key="category.id"
              type="button"
              class="shops-page__chip"
              :class="{ 'is-active': filters.categoryId === category.id }"
              @click="filters.categoryId = filters.categoryId === category.id ? undefined : category.id; applyFilters()"
            >
              {{ category.name }}
            </button>
          </div>
        </div>
      </div>

      <div class="shops-page__actions">
        <el-button text @click="resetFilters">清空条件</el-button>
      </div>
    </section>

    <el-skeleton :rows="8" animated :loading="loading">
      <template v-if="shops.length">
        <section class="shops-page__grid page-block">
          <ShopCard v-for="shop in shops" :key="shop.id" :shop="shop" />
        </section>
      </template>
      <template v-else>
        <div class="surface shops-page__empty page-block">
          <el-empty description="没有找到符合条件的店铺，换个关键词试试。" />
        </div>
      </template>
    </el-skeleton>

    <section class="shops-page__pagination">
      <el-pagination
        background
        layout="prev, pager, next"
        :page-size="filters.pageSize"
        :current-page="filters.current"
        :total="total"
        @current-change="handlePageChange"
      />
    </section>
  </div>
</template>

<style scoped lang="scss">
.shops-page {
  padding-top: 20px;
}

.shops-page__hero {
  padding: 24px;
}

.shops-page__hero-top {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: flex-start;
}

.shops-page__result {
  display: grid;
  justify-items: center;
  gap: 6px;
  min-width: 120px;
  padding: 16px;
  border-radius: 16px;
  background: #fff8e8;
}

.shops-page__result strong {
  color: #ff7a00;
  font-family: var(--font-display);
  font-size: 30px;
}

.shops-page__result span {
  color: var(--color-body);
  font-size: 12px;
}

.shops-page__search {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 180px auto;
  gap: 12px;
  margin-top: 20px;
}

.shops-page__filters {
  display: grid;
  gap: 16px;
  margin-top: 20px;
}

.shops-page__row {
  display: grid;
  grid-template-columns: 52px minmax(0, 1fr);
  gap: 16px;
}

.shops-page__label {
  padding-top: 10px;
  color: var(--color-muted);
  font-size: 13px;
}

.shops-page__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.shops-page__chip {
  padding: 10px 14px;
  border: 0;
  border-radius: 999px;
  background: #fff7e8;
  color: #7a5d2c;
  font: inherit;
  cursor: pointer;
}

.shops-page__chip.is-active {
  background: linear-gradient(90deg, #ffb400, #ff7a00);
  color: #fff;
}

.shops-page__actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 8px;
}

.shops-page__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.shops-page__empty {
  padding: 22px;
}

.shops-page__pagination {
  display: flex;
  justify-content: center;
  margin-top: 32px;
}

@media (max-width: 1100px) {
  .shops-page__grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 900px) {
  .shops-page__search,
  .shops-page__hero-top,
  .shops-page__row,
  .shops-page__grid {
    grid-template-columns: 1fr;
  }

  .shops-page__hero-top {
    display: grid;
  }
}
</style>
