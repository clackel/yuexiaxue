<template>
  <div class="page my">
    <header class="page-head my-head">
      <h1>我的文章</h1>
      <UiButton variant="primary" to="/editor"><PenLine :size="18" aria-hidden="true" />写文章</UiButton>
    </header>

    <UiSkeleton v-if="loading && !data" :lines="6" />
    <UiEmpty v-else-if="error" text="没有加载出来"><UiButton @click="reload">再试一次</UiButton></UiEmpty>
    <template v-else-if="data">
      <section v-if="data.pending.length" class="group" aria-labelledby="pending-title">
        <h2 id="pending-title">待确认 <small>你的 AI 写的草稿，发布前只有你能看到</small></h2>
        <ul>
          <ArticleRow v-for="article in data.pending" :key="article.id" :article="article" author>
            <UiButton size="sm" variant="primary" :disabled="busy" @click="publish(article)">发布</UiButton>
            <UiButton size="sm" variant="ghost" :to="`/editor/${article.id}`">修改</UiButton>
            <UiButton size="sm" variant="ghost" @click="remove(article)">删除</UiButton>
          </ArticleRow>
        </ul>
      </section>

      <section v-if="drafts.length" class="group" aria-labelledby="draft-title">
        <h2 id="draft-title">草稿</h2>
        <ul>
          <ArticleRow v-for="article in drafts" :key="article.id" :article="article">
            <UiButton size="sm" variant="ghost" @click="remove(article)">删除</UiButton>
          </ArticleRow>
        </ul>
      </section>

      <section class="group" aria-labelledby="published-title">
        <h2 id="published-title">已发布</h2>
        <p v-if="!published.length" class="none">还没有发布过文章。</p>
        <ul v-else>
          <ArticleRow v-for="article in published" :key="article.id" :article="article">
            <UiButton size="sm" variant="ghost" :to="`/editor/${article.id}`">编辑</UiButton>
            <UiButton size="sm" variant="ghost" @click="remove(article)">删除</UiButton>
          </ArticleRow>
        </ul>
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { PenLine } from '@lucide/vue'
import { articleApi } from '../api'
import ArticleRow from '../components/article/ArticleRow.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { confirm } from '../components/ui/confirm'
import { toast } from '../components/ui/toast'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'

const busy = ref(false)
const { data, loading, error, reload } = useAsync(async () => {
  const [mine, pending] = await Promise.all([articleApi.mine(), articleApi.pending()])
  return { mine, pending }
})
const drafts = computed(() => data.value.mine.filter((article) => article.status === 'draft'))
const published = computed(() => data.value.mine.filter((article) => article.status === 'published'))

const run = async (action, message) => {
  busy.value = true
  try {
    await action()
    toast.success(message)
    await reload()
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    busy.value = false
  }
}

const publish = async (item) => {
  const agreed = await confirm({ title: `发布《${item.title}》？`, text: '发布后所有人都能看到。', action: '发布' })
  if (!agreed) return
  run(async () => {
    const { title, content, tags, updateTime } = await articleApi.detail(item.id)
    await articleApi.update(item.id, { title, content, tags, status: 'published', baseUpdateTime: updateTime })
  }, '发布了')
}

const remove = async (item) => {
  const agreed = await confirm({
    title: `删除《${item.title}》？`,
    text: '评论和喜欢也会一起删除，无法恢复。',
    action: '删除',
    danger: true,
  })
  if (agreed) run(() => articleApi.remove(item.id), '已删除')
}

usePageTitle('我的文章')
onMounted(reload)
</script>

<style scoped>
.my {
  max-width: 860px;
}

.my-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.group {
  margin-bottom: 40px;
}

.group h2 {
  font-size: var(--text-lg);
}

.group small {
  margin-left: 8px;
  color: var(--ink-3);
  font-size: var(--text-xs);
  font-weight: 400;
}

.none {
  padding: 16px 0;
  color: var(--ink-2);
}
</style>
