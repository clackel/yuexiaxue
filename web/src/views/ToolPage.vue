<template>
  <div class="page">
    <template v-if="tool">
      <header class="page-head">
        <RouterLink class="back" to="/tools"><ChevronLeft :size="18" aria-hidden="true" />小工具</RouterLink>
        <h1>{{ tool.title }}</h1>
        <p>{{ tool.summary }}</p>
      </header>
      <component :is="component" :key="tool.name" />
    </template>
    <UiEmpty v-else heading text="没有这个小工具"><UiButton to="/tools">看看有哪些</UiButton></UiEmpty>
  </div>
</template>

<script setup>
import { computed, defineAsyncComponent } from 'vue'
import { ChevronLeft } from '@lucide/vue'
import { useRoute } from 'vue-router'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import { usePageTitle } from '../composables/usePageTitle'
import { findTool } from '../tools/registry'

const route = useRoute()
const tool = computed(() => findTool(route.params.name))
// 每个工具单独打包，打开时才下载
const component = computed(() => tool.value && defineAsyncComponent(tool.value.component))

usePageTitle(() => tool.value?.title || '小工具')
</script>

<style scoped>
.back {
  margin-bottom: 10px;
  display: inline-flex;
  align-items: center;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.back:hover {
  color: var(--accent);
}
</style>
