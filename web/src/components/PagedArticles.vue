<template>
  <UiSkeleton v-if="loading && !data" :lines="6" />
  <UiEmpty v-else-if="error" text="没有加载出来"><UiButton @click="load">再试一次</UiButton></UiEmpty>
  <template v-else-if="data">
    <UiEmpty v-if="!data.items.length" :image="mediaUrl(settings.emptyImage)" :text="emptyText">
      <UiButton to="/">去看看文章</UiButton>
    </UiEmpty>
    <template v-else>
      <h2 class="sr-only">文章列表</h2>
      <ArticleGrid :articles="data.items" />
      <UiPagination :page="page" :total-pages="data.totalPages" :link="(value) => ({ query: { page: value } })" />
    </template>
  </template>
</template>

<script setup>
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useAsync } from '../composables/useAsync'
import { useSite } from '../composables/useSite'
import { mediaUrl } from '../utils/media'
import ArticleGrid from './article/ArticleGrid.vue'
import UiButton from './ui/UiButton.vue'
import UiEmpty from './ui/UiEmpty.vue'
import UiPagination from './ui/UiPagination.vue'
import UiSkeleton from './ui/UiSkeleton.vue'

const props = defineProps({
  // ({ page }) => Promise<分页结果>
  loader: { type: Function, required: true },
  emptyText: { type: String, required: true },
})

const route = useRoute()
const { settings } = useSite()
const page = computed(() => Math.max(Number.parseInt(route.query.page, 10) || 1, 1))
const { data, loading, error, reload } = useAsync((params) => props.loader(params))
const load = () => reload({ page: page.value })

watch(page, load, { immediate: true })
</script>
