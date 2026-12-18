<script setup lang="ts">
withDefaults(defineProps<{ size?: number }>(), { size: 24 })
</script>
<template>
  <img src="/favicon.svg" alt="" aria-hidden="true" :width="size" :height="size" />
</template>
