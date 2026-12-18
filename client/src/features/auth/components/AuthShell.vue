<script setup lang="ts">
import { useMediaQuery } from '@vueuse/core'
import BrandWordmark from '@/components/BrandWordmark.vue'
import PublicLegalNotices from '@/components/legal/PublicLegalNotices.vue'
import AuthAppearanceToolbar from './AuthAppearanceToolbar.vue'

withDefaults(defineProps<{ heading: string; description?: string; wide?: boolean }>(), { description: undefined, wide: false })

// The illustration sits beside the form when the window is wider than tall, and above it otherwise.
const split = useMediaQuery('(min-width: 60rem) and (min-aspect-ratio: 1/1)')
</script>

<template>
  <div
    class="auth-sky relative isolate flex min-h-svh flex-col overflow-x-clip bg-background"
    :class="split ? 'px-[clamp(3rem,8vw,24rem)] pt-20 pb-7' : ['items-center px-6 pt-(--auth-sky-height) pb-6', { 'is-tall': wide }]"
  >
    <img
      src="/valley.svg"
      alt=""
      aria-hidden="true"
      class="pointer-events-none absolute -z-10 object-cover"
      :class="split ? 'inset-y-0 end-0 h-full w-[min(52%,calc(100%-32rem))]' : 'inset-x-0 top-0 h-[calc(var(--auth-sky-height)-2rem)] w-full'"
    />
    <AuthAppearanceToolbar />

    <section
      class="relative w-full"
      :class="[split ? 'my-auto' : 'mb-auto', wide ? 'max-w-[26rem]' : 'max-w-[22.5rem]']"
      aria-labelledby="auth-heading"
    >
      <p class="text-foreground" :class="split ? 'mb-10' : 'mb-7'">
        <span class="sr-only">Leafbound</span>
        <BrandWordmark :height="split ? 34 : 30" />
      </p>
      <header :class="split ? 'mb-6' : 'mb-5'">
        <h1
          id="auth-heading"
          class="font-serif font-semibold tracking-[-0.01em] text-foreground"
          :class="split ? 'text-[1.625rem]/8' : 'text-[1.375rem]/7'"
        >
          {{ heading }}
        </h1>
        <p v-if="description" class="mt-1 text-sm text-muted-foreground">{{ description }}</p>
      </header>

      <slot />
    </section>

    <div class="relative mt-10 flex"><PublicLegalNotices /></div>
  </div>
</template>

<style scoped>
.auth-sky {
  --auth-sky-height: clamp(10rem, 29svh, 17rem);
}

/* A long form starts higher, so its first field is still on the first screen. */
.auth-sky.is-tall {
  --auth-sky-height: clamp(9rem, 23svh, 14rem);
}
</style>
