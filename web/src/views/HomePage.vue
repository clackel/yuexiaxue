<template>
  <div class="page">
    <CoverBanner class="home-cover" />

    <header class="intro">
      <h1 class="sr-only">月下雪</h1>
      <p>{{ settings.tagline }}</p>
      <RouterLink class="tonight" to="/tools/moon-calendar">
        <MoonMark :size="38" />
        <span>
          <b>今晚{{ moonName() }}</b>
          <small v-if="lunarText()">农历{{ lunarText() }}</small>
        </span>
      </RouterLink>
    </header>

    <nav v-if="tags.data.value?.length" class="filters" aria-label="按标签筛选">
      <RouterLink to="/" :aria-current="query.tag ? undefined : 'true'">全部</RouterLink>
      <RouterLink
        v-for="tag in visibleTags"
        :key="tag"
        :to="{ path: '/', query: { tag } }"
        :aria-current="query.tag === tag ? 'true' : undefined"
      >
        {{ tag }}
      </RouterLink>
      <RouterLink to="/archive" class="more">更多标签</RouterLink>
    </nav>

    <UiSkeleton v-if="list.loading.value && !list.data.value" :lines="8" />
    <UiEmpty v-else-if="list.error.value" text="文章没有加载出来">
      <UiButton @click="load">再试一次</UiButton>
    </UiEmpty>
    <UiEmpty v-else-if="list.data.value && !list.data.value.items.length" :image="emptyImage" text="这里还没有文章" />
    <template v-else-if="list.data.value">
      <ArticleGrid :articles="list.data.value.items" feature :aria-busy="list.loading.value" />
      <UiPagination :page="query.page" :total-pages="list.data.value.totalPages" :link="pageLink" />
    </template>
  </div>
</template>

<script setup>
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { articleApi } from '../api'
import ArticleGrid from '../components/article/ArticleGrid.vue'
import CoverBanner from '../components/CoverBanner.vue'
import MoonMark from '../components/MoonMark.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiPagination from '../components/ui/UiPagination.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'
import { useSite } from '../composables/useSite'
import { buildArticleQuery, normalizeArticleQuery } from '../utils/articleQuery'
import { mediaUrl } from '../utils/media'
import { lunarText } from '../utils/lunar'
import { moonName } from '../utils/moonPhase'

// 第一篇是横向大卡片，其余 12 篇正好铺满 2 列或 3 列
const PAGE_SIZE = 13
const TAG_COUNT = 8

const route = useRoute()
const { settings } = useSite()
const emptyImage = computed(() => mediaUrl(settings.value.emptyImage))

const query = computed(() => normalizeArticleQuery(route.query))
const list = useAsync(() => articleApi.page({ page: query.value.page, pageSize: PAGE_SIZE, tag: query.value.tag }))
const tags = useAsync(articleApi.tags)

const load = () => list.reload()
const pageLink = (page) => ({ path: '/', query: buildArticleQuery({ tag: query.value.tag, page }) })

const visibleTags = computed(() => {
  const names = (tags.data.value || []).slice(0, TAG_COUNT).map((item) => item.name)
  // 从文章里点进来的冷门标签也要显示出来
  return query.value.tag && !names.includes(query.value.tag) ? [query.value.tag, ...names] : names
})

usePageTitle(() => query.value.tag)
watch(() => [query.value.tag, query.value.page], load, { immediate: true })
tags.reload()
</script>

<style scoped>
.home-cover {
  margin-top: 4px;
}

.intro {
  padding: 20px 0 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.intro p {
  font-size: clamp(18px, 2.2vw, 22px);
  font-weight: 500;
}

.tonight {
  flex: none;
  display: flex;
  align-items: center;
  gap: 12px;
}

.tonight span {
  display: grid;
  line-height: 1.45;
}

.tonight b {
  font-size: 15px;
  font-weight: 600;
}

.tonight small {
  color: var(--ink-3);
  font-size: var(--text-xs);
}

.tonight:hover b {
  color: var(--accent);
}

.filters {
  margin-bottom: 20px;
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.filters a {
  min-height: 36px;
  padding: 0 13px;
  border-radius: var(--radius-sm);
  display: inline-flex;
  align-items: center;
  color: var(--ink-2);
  font-size: 15px;
  white-space: nowrap;
}

.filters a:hover {
  background: var(--surface-2);
  color: var(--ink);
}

.filters a[aria-current='true'] {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}

.filters .more {
  color: var(--ink-3);
}

@media (max-width: 620px) {
  .intro {
    padding: 16px 0 12px;
  }

  .tonight {
    gap: 8px;
  }

  .filters {
    margin: 0 calc(var(--gutter) * -1) 12px;
    padding: 4px var(--gutter);
    flex-wrap: nowrap;
    overflow-x: auto;
    scrollbar-width: none;
  }
}
</style>
