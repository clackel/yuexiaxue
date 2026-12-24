<template>
  <article class="card" :class="{ 'card--feature': feature, 'card--text': !article.cover }">
    <div v-if="article.cover" class="card-image">
      <img
        :src="thumbUrl(article.cover.url, 480)"
        :srcset="`${thumbUrl(article.cover.url, 480)} 480w, ${thumbUrl(article.cover.url, 1200)} 1200w`"
        :sizes="feature ? '(max-width: 760px) 100vw, 620px' : '(max-width: 620px) 120px, 360px'"
        :loading="feature ? 'eager' : 'lazy'"
        :class="{ tall: article.cover.height > article.cover.width * 1.15 }"
        alt=""
      />
    </div>
    <div class="card-body">
      <component :is="feature ? 'h2' : 'h3'" class="card-title">
        <RouterLink :to="`/articles/${article.id}`">{{ article.title }}</RouterLink>
      </component>
      <p v-if="article.excerpt" class="card-excerpt">{{ article.excerpt }}</p>
      <TagLinks v-if="feature" class="card-tags" :tags="article.tags" />
      <footer class="card-foot meta">
        <span>{{ article.authorNickname || '匿名用户' }}</span>
        <time :datetime="article.createTime">{{ formatShortDate(article.createTime) }}</time>
        <span v-if="article.commentCount" class="card-count">
          <MessageCircle :size="14" aria-hidden="true" /><span class="sr-only">评论</span>{{ article.commentCount }}
        </span>
        <span v-if="article.likeCount" class="card-count">
          <Heart :size="14" aria-hidden="true" /><span class="sr-only">喜欢</span>{{ article.likeCount }}
        </span>
      </footer>
    </div>
  </article>
</template>

<script setup>
import { Heart, MessageCircle } from '@lucide/vue'
import { formatShortDate } from '../../utils/date'
import { thumbUrl } from '../../utils/media'
import TagLinks from './TagLinks.vue'

defineProps({
  article: { type: Object, required: true },
  // 列表第一篇用横向大卡片
  feature: { type: Boolean, default: false },
})
</script>

<style scoped>
.card {
  position: relative;
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: flex;
  flex-direction: column;
  background: var(--surface);
  transition: border-color 0.15s;
}

.card:hover {
  border-color: var(--line-strong);
}

.card:has(.card-title a:focus-visible) {
  box-shadow: var(--focus);
}

.card-image {
  aspect-ratio: 3 / 2;
  overflow: hidden;
  background: var(--surface-2);
}

.card-image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.35s ease;
}

/* 长图从上往下看，标题通常在顶部 */
.card-image img.tall {
  object-position: 50% 12%;
}

.card:hover .card-image img {
  transform: scale(1.025);
}

.card-body {
  min-width: 0;
  padding: 16px 18px 16px;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.card-title {
  font-size: 17px;
  line-height: 1.5;
}

/* 整张卡片都能点，但仍是真正的链接，可以新标签页打开 */
.card-title a::after {
  content: '';
  position: absolute;
  inset: 0;
}

.card-title a:focus-visible {
  box-shadow: none;
}

.card:hover .card-title a {
  color: var(--accent);
}

.card-excerpt {
  overflow: hidden;
  display: -webkit-box;
  color: var(--ink-2);
  font-size: var(--text-sm);
  line-height: 1.75;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card-tags {
  position: relative;
  z-index: 1;
  width: fit-content;
}

.card-foot {
  margin-top: auto;
  padding-top: 4px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 12px;
}

.card-count {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

/* 没有配图：不硬塞图，用文字填满同样的高度 */
.card--text .card-body {
  padding: 22px 22px 18px;
  gap: 12px;
}

.card--text .card-title {
  font-size: 19px;
}

.card--text .card-excerpt {
  font-size: 15px;
  line-height: 1.85;
  -webkit-line-clamp: 8;
}

@media (min-width: 761px) {
  .card--feature:not(.card--text) {
    display: grid;
    grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
  }

  .card--feature .card-image {
    aspect-ratio: 16 / 10;
  }

  .card--feature .card-body {
    padding: 36px;
    justify-content: center;
    gap: 14px;
  }

  .card--feature .card-foot {
    margin-top: 6px;
  }
}

.card--feature .card-title {
  font-size: clamp(20px, 2.4vw, 27px);
  line-height: 1.4;
}

.card--feature .card-excerpt {
  font-size: 15px;
  line-height: 1.85;
  -webkit-line-clamp: 4;
}

/* 手机：除第一篇外改成左文右图，一屏能看到更多 */
@media (max-width: 620px) {
  .card:not(.card--feature, .card--text) {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 112px;
    align-items: stretch;
  }

  .card:not(.card--feature, .card--text) .card-image {
    margin: 12px 12px 12px 0;
    aspect-ratio: auto;
    border-radius: 10px;
    order: 2;
  }

  .card:not(.card--feature, .card--text) .card-body {
    padding: 14px;
  }

  .card:not(.card--feature) .card-title {
    font-size: 16px;
  }

  .card--text .card-body {
    padding: 16px 14px;
    gap: 8px;
  }

  .card--text .card-excerpt {
    font-size: var(--text-sm);
    -webkit-line-clamp: 3;
  }
}
</style>
