<template>
  <div class="page">
    <header class="page-head">
      <h1>归档</h1>
      <p v-if="articles.data.value">一共 {{ articles.data.value.length }} 篇</p>
    </header>

    <section v-if="tags.data.value?.length" class="tags" aria-label="所有标签">
      <RouterLink v-for="tag in tags.data.value" :key="tag.name" :to="{ path: '/', query: { tag: tag.name } }">
        {{ tag.name }}<small>{{ tag.articleCount ?? tag.count }}</small>
      </RouterLink>
    </section>

    <UiSkeleton v-if="articles.loading.value" :lines="10" />
    <UiEmpty v-else-if="articles.error.value" text="归档没有加载出来">
      <UiButton @click="articles.reload()">再试一次</UiButton>
    </UiEmpty>
    <template v-else>
      <section v-for="year in years" :key="year.year" class="year">
        <h2>{{ year.year }}</h2>
        <div v-for="month in year.months" :key="month.month" class="month">
          <h3>{{ month.month }} 月</h3>
          <ul>
            <li v-for="item in month.items" :key="item.id">
              <RouterLink :to="`/articles/${item.id}`">
                <time :datetime="item.createTime">{{ item.day }} 日</time>
                <span>{{ item.title }}</span>
              </RouterLink>
            </li>
          </ul>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { articleApi } from '../api'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'
import { groupByMonth } from '../utils/archive'

const articles = useAsync(articleApi.archive)
const tags = useAsync(articleApi.tags)
const years = computed(() => groupByMonth(articles.data.value))

usePageTitle('归档')
articles.reload()
tags.reload()
</script>

<style scoped>
.tags {
  margin-bottom: 44px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tags a {
  min-height: 34px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  display: inline-flex;
  align-items: center;
  gap: 7px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: var(--text-sm);
}

.tags a:hover {
  background: var(--accent);
  color: var(--accent-ink);
}

.tags small {
  opacity: 0.75;
  font-size: 12px;
}

.year + .year {
  margin-top: 48px;
}

.year h2 {
  margin-bottom: 12px;
  font-size: var(--text-2xl);
}

.month {
  padding: 18px 0;
  border-top: 1px solid var(--line);
  display: grid;
  grid-template-columns: 110px minmax(0, 1fr);
}

.month h3 {
  padding-top: 7px;
  color: var(--ink-2);
  font-size: var(--text-md);
  font-weight: 500;
}

.month a {
  padding: 7px 0;
  display: flex;
  gap: 18px;
}

.month a:hover span {
  color: var(--accent);
}

.month time {
  flex: none;
  width: 46px;
  color: var(--ink-3);
  font-size: var(--text-sm);
  line-height: 27px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

@media (max-width: 620px) {
  .month {
    display: block;
  }

  .month time {
    text-align: left;
  }
}
</style>
