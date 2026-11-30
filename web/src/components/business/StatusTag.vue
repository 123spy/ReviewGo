<script setup lang="ts">
import { computed } from 'vue';
import { resolveOption } from '@/utils/format';

const props = defineProps<{
  value?: number | string;
  options: Array<{ label: string; value: number | string; type?: string }>;
}>();

const option = computed(() => resolveOption(props.options, props.value));
</script>

<template>
  <el-tag :type="option.type as 'success' | 'warning' | 'danger' | 'info'" effect="light" round>
    {{ option.label }}
  </el-tag>
</template>
