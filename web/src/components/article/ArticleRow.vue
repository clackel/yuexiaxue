<template>
  <li class="row">
    <img v-if="article.cover" :src="thumbUrl(article.cover.url, 480)" alt="" loading="lazy" />
    <div class="row-main">
      <RouterLink :to="to">{{ article.title }}</RouterLink>
      <p class="meta">
        <span v-if="author">{{ article.authorNickname }}</span>
        <time :datetime="time">{{ isDraft ? `${formatAgo(time)}改过` : formatDate(time) }}</time>
        <span v-if="article.viewCount">{{ article.viewCount }} 次阅读</span>
        <span v-if="article.commentCount">{{ article.commentCount }} 条评论</span>
        <span v-if="article.likeCount">{{ article.likeCount }} 个喜欢</span>
      </p>
    </div>
    <div class="row-actions"><slot /></div>
  </li>
</template>

<script setup>
import { computed } from 'vue'
import { formatAgo, formatDate } from '../../utils/date'
import { thumbUrl } from '../../utils/media'

const props = defineProps({
  article: { type: Object, required: true },
  author: { type: Boolean, default: false },
})

const isDraft = computed(() => props.article.status === 'draft')
const time = computed(() => (isDraft.value ? props.article.updateTime : props.article.createTime))
// 自己的草稿点开直接接着写，AI 的草稿先看效果
const to = computed(() =>
  isDraft.value && !props.author ? `/editor/${props.article.id}` : `/articles/${props.article.id}`
)
</script>

<style scoped>
.row {
  padding: 14px 0;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  gap: 14px;
}

.row img {
  width: 72px;
  height: 52px;
  border-radius: 8px;
  flex: none;
  object-fit: cover;
}

.row-main {
  min-width: 0;
  flex: 1;
}

.row-main a {
  font-weight: 500;
}

.row-main a:hover {
  color: var(--accent);
}

.meta {
  display: flex;
  flex-wrap: wrap;
  gap: 0 12px;
}

.row-actions {
  flex: none;
  display: flex;
  gap: 4px;
}

@media (max-width: 620px) {
  .row {
    flex-wrap: wrap;
  }

  .row-actions {
    width: 100%;
  }
}
</style>
