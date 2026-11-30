<script setup lang="ts">
import { onMounted } from 'vue';
import { Plus } from '@element-plus/icons-vue';
import type { UploadProps } from 'element-plus';
import { useMerchantConsole } from '@/composables/useMerchantConsole';
import { formatNumber } from '@/utils/format';

const { shops, selectedShop, imageMedia, videoMedia, uploadLoading, refreshAll, selectShop, handleDeleteMedia, uploadMedia } =
  useMerchantConsole();

const handleImageUpload: UploadProps['onChange'] = async (uploadFile) => {
  if (!uploadFile.raw) {
    return;
  }
  await uploadMedia('image', [uploadFile.raw]);
};

const handleVideoUpload: UploadProps['onChange'] = async (uploadFile) => {
  if (!uploadFile.raw) {
    return;
  }
  await uploadMedia('video', [uploadFile.raw]);
};

onMounted(refreshAll);
</script>

<template>
  <div class="dashboard-page">
    <section class="surface dashboard-hero dashboard-hero--split">
      <div>
        <div class="section-eyebrow">Media</div>
        <h1 class="dashboard-hero__title">素材中心</h1>
        <p class="dashboard-hero__copy">店铺详情页展示的图片和视频都在这里管理，更新后前台会更完整。</p>
      </div>

      <div class="merchant-media__hero-card soft-card">
        <span>当前素材</span>
        <strong>{{ formatNumber(imageMedia.length + videoMedia.length) }}</strong>
      </div>
    </section>

    <section class="merchant-media__switch">
      <button
        v-for="shop in shops"
        :key="shop.id"
        type="button"
        class="surface merchant-media__chip"
        :class="{ 'is-active': selectedShop?.id === shop.id }"
        @click="selectShop(shop.id)"
      >
        {{ shop.name }}
      </button>
    </section>

    <section class="dashboard-grid-2">
      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Images</div>
            <h3>门店图片</h3>
          </div>
          <el-upload :show-file-list="false" :auto-upload="false" accept="image/*" :on-change="handleImageUpload">
            <el-button type="primary" round :icon="Plus" :loading="uploadLoading">上传图片</el-button>
          </el-upload>
        </div>

        <div v-if="imageMedia.length" class="merchant-media__grid">
          <article v-for="media in imageMedia" :key="media.id" class="soft-card merchant-media__card">
            <img :src="media.url" :alt="media.fileName" />
            <div class="merchant-media__card-foot">
              <span>{{ media.fileName || '门店图片' }}</span>
              <el-button text type="danger" @click="handleDeleteMedia(media.id)">删除</el-button>
            </div>
          </article>
        </div>

        <el-empty v-else description="还没有上传图片" />
      </div>

      <div class="surface dashboard-panel">
        <div class="dashboard-panel__head">
          <div>
            <div class="section-eyebrow">Videos</div>
            <h3>门店视频</h3>
          </div>
          <el-upload :show-file-list="false" :auto-upload="false" accept="video/*" :on-change="handleVideoUpload">
            <el-button round plain :icon="Plus" :loading="uploadLoading">上传视频</el-button>
          </el-upload>
        </div>

        <div v-if="videoMedia.length" class="merchant-media__stack">
          <article v-for="media in videoMedia" :key="media.id" class="soft-card merchant-media__video">
            <video :src="media.url" controls preload="metadata" />
            <div class="merchant-media__card-foot">
              <span>{{ media.fileName || '门店视频' }}</span>
              <el-button text type="danger" @click="handleDeleteMedia(media.id)">删除</el-button>
            </div>
          </article>
        </div>

        <el-empty v-else description="还没有上传视频" />
      </div>
    </section>
  </div>
</template>

<style scoped lang="scss">
.merchant-media__hero-card {
  display: grid;
  align-content: center;
  gap: 10px;
  padding: 24px;
}

.merchant-media__hero-card span {
  color: var(--color-muted);
  font-size: 12px;
}

.merchant-media__hero-card strong {
  color: var(--color-title);
  font-family: var(--font-display);
  font-size: 34px;
}

.merchant-media__switch {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.merchant-media__chip {
  padding: 12px 18px;
  border: 1px solid var(--color-line);
  cursor: pointer;
  font-weight: 600;
}

.merchant-media__chip.is-active,
.merchant-media__chip:hover {
  border-color: rgba(217, 101, 51, 0.34);
}

.merchant-media__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.merchant-media__stack {
  display: grid;
  gap: 16px;
}

.merchant-media__card,
.merchant-media__video {
  overflow: hidden;
}

.merchant-media__card img,
.merchant-media__video video {
  width: 100%;
  object-fit: cover;
}

.merchant-media__card img {
  height: 220px;
}

.merchant-media__video video {
  max-height: 280px;
  background: #000;
}

.merchant-media__card-foot {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 16px;
}

.merchant-media__card-foot span {
  color: var(--color-body);
  font-size: 13px;
}

@media (max-width: 960px) {
  .merchant-media__grid {
    grid-template-columns: 1fr;
  }
}
</style>
