<template>
  <div class="page">
    <header class="page-head">
      <h1>关注的人</h1>
      <p>他们最近写的文章。</p>
    </header>
    <PagedArticles :loader="load" empty-text="还没有新文章，在作者主页可以关注对方" />
  </div>
</template>

<script setup>
import { articleApi } from '../api'
import PagedArticles from '../components/PagedArticles.vue'
import { usePageTitle } from '../composables/usePageTitle'

usePageTitle('关注的人')
const load = ({ page }) => articleApi.page({ page, scope: 'following' })
</script>
