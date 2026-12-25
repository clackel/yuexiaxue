<template>
  <div class="page">
    <header class="page-head search-head">
      <h1>搜索</h1>
      <form role="search" @submit.prevent="submit">
        <label class="sr-only" for="search-input">搜索文章</label>
        <input
          id="search-input"
          ref="input"
          v-model="keyword"
          class="input"
          type="search"
          maxlength="80"
          placeholder="标题、正文或标签"
          enterkeyhint="search"
        />
        <UiButton type="submit" variant="primary">搜索</UiButton>
      </form>
    </header>

    <template v-if="query.keyword">
      <UiSkeleton v-if="loading && !data" :lines="6" />
      <UiEmpty v-else-if="error" text="搜索没有成功"><UiButton @click="load">再试一次</UiButton></UiEmpty>
      <template v-else-if="data">
        <p class="count" role="status">
          {{
            data.total
              ? `找到 ${data.total} 篇和“${query.keyword}”有关的文章`
              : `没有找到和“${query.keyword}”有关的文章，换个词试试`
          }}
        </p>
        <h2 class="sr-only">搜索结果</h2>
        <ArticleGrid :articles="data.items" />
        <UiPagination :page="query.page" :total-pages="data.totalPages" :link="pageLink" />
      </template>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { articleApi } from '../api'
import ArticleGrid from '../components/article/ArticleGrid.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiPagination from '../components/ui/UiPagination.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'
import { buildArticleQuery, normalizeArticleQuery } from '../utils/articleQuery'

const route = useRoute()
const router = useRouter()
const input = ref(null)
const keyword = ref('')
const query = computed(() => normalizeArticleQuery(route.query))
const { data, loading, error, reload } = useAsync(articleApi.page)

const load = () => query.value.keyword && reload({ keyword: query.value.keyword, page: query.value.page })
const submit = () => router.push({ path: '/search', query: buildArticleQuery({ keyword: keyword.value }) })
const pageLink = (page) => ({ path: '/search', query: buildArticleQuery({ keyword: query.value.keyword, page }) })

usePageTitle(() => (query.value.keyword ? `搜索 ${query.value.keyword}` : '搜索'))
watch(
  () => [query.value.keyword, query.value.page],
  ([word]) => {
    keyword.value = word
    load()
  },
  { immediate: true }
)
onMounted(() => !query.value.keyword && input.value?.focus())
</script>

<style scoped>
.search-head form {
  max-width: 560px;
  margin-top: 16px;
  display: flex;
  gap: 10px;
}

.count {
  margin-bottom: 20px;
  color: var(--ink-2);
}
</style>
