<script setup lang="ts">
import { BookOpen, Library, Bookmark, Search } from '@lucide/vue'
import { useI18n } from 'vue-i18n'
import { useCommandPalette } from '@/features/command-palette/composables/useCommandPalette'
const { t } = useI18n()
const { openPalette } = useCommandPalette()
const destinations = [
  { path: '/', icon: BookOpen, label: 'titles.dashboard' },
  { path: '/libraries', icon: Library, label: 'titles.libraries' },
  { path: '/collections', icon: Bookmark, label: 'titles.collections' },
]
function search() {
  openPalette()
}
</script>
<template>
  <nav
    class="relative grid shrink-0 grid-cols-4 border-t border-border bg-card pb-[env(safe-area-inset-bottom)] text-[11px] text-muted-foreground md:hidden"
  >
    <RouterLink
      v-for="dest in destinations"
      :key="dest.path"
      :to="dest.path"
      exact-active-class="text-primary font-semibold"
      class="flex min-h-15 flex-col items-center justify-center gap-1"
    >
      <component :is="dest.icon" :size="20" aria-hidden="true" />
      <span class="max-w-full truncate">{{ t(dest.label) }}</span>
    </RouterLink>
    <button type="button" class="flex flex-col items-center justify-center gap-1" @click="search">
      <Search :size="20" aria-hidden="true" />{{ t('common.search') }}
    </button>
  </nav>
</template>
