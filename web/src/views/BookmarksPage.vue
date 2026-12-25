<template>
  <div class="page">
    <header class="page-head"><h1>我的收藏</h1></header>
    <PagedArticles :loader="articleApi.bookmarks" empty-text="还没有收藏文章，看到喜欢的点一下“收藏”就会出现在这里" />
  </div>
</template>

<script setup>
import { articleApi } from '../api'
import PagedArticles from '../components/PagedArticles.vue'
import { usePageTitle } from '../composables/usePageTitle'

usePageTitle('我的收藏')
</script>
