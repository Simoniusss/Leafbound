<script setup lang="ts">
import BrandMark from './BrandMark.vue'
withDefaults(defineProps<{ height?: number }>(), { height: 16 })
</script>
<template>
  <span
    aria-hidden="true"
    class="inline-flex items-center gap-[0.32em] font-serif font-semibold tracking-[-0.05em] leading-none"
    :style="{ fontSize: height * 1.28 + 'px' }"
  >
    <BrandMark :size="Math.round(height * 1.62)" />Leafbound
  </span>
</template>
