<template>
  <div class="page">
    <UiSkeleton v-if="loading && !article" class="article article-loading" :lines="9" />
    <UiEmpty v-else-if="error" heading :image="mediaUrl(settings.notFoundImage)" text="没有找到这篇文章，可能已经删除">
      <UiButton to="/">回到文章列表</UiButton>
    </UiEmpty>

    <template v-else-if="article">
      <article class="article">
        <header class="article-head">
          <p v-if="isDraft" class="draft-note">
            {{ isOwner ? '这是草稿，只有你能看到。' : '这是你的 AI 写的草稿，确认后可以在“我的文章”里发布。' }}
          </p>
          <h1>{{ article.title }}</h1>
          <div class="byline">
            <component
              :is="article.authorDeleted ? 'span' : RouterLink"
              class="author"
              :to="`/users/${article.authorId}`"
            >
              <UiAvatar :src="mediaUrl(article.authorAvatar)" :name="article.authorNickname || ''" :size="28" />
              {{ article.authorNickname || '匿名用户' }}
            </component>
            <time :datetime="article.createTime">{{ formatDate(article.createTime) }}</time>
            <span v-if="article.readMinutes">约 {{ article.readMinutes }} 分钟</span>
            <span v-if="article.viewCount">{{ article.viewCount }} 次阅读</span>
          </div>
        </header>

        <nav v-if="headings.length > 2" class="toc" aria-label="目录">
          <a v-for="item in headings" :key="item.id" :href="`#${item.id}`" :class="`toc-${item.level}`">{{
            item.text
          }}</a>
        </nav>

        <MarkdownContent :source="body" :images="article.images" @open-image="viewing = $event" />

        <footer class="article-foot">
          <TagLinks :tags="article.tags" />
          <div class="actions">
            <UiButton v-if="!isDraft" :aria-pressed="article.likedByMe" :disabled="liking" @click="toggleLike">
              <Heart :size="18" :fill="article.likedByMe ? 'currentColor' : 'none'" aria-hidden="true" />喜欢
              <template v-if="article.likeCount">{{ article.likeCount }}</template>
            </UiButton>
            <UiButton
              v-if="!isDraft"
              :aria-pressed="article.bookmarkedByMe"
              :disabled="bookmarking"
              @click="toggleBookmark"
            >
              <Bookmark :size="18" :fill="article.bookmarkedByMe ? 'currentColor' : 'none'" aria-hidden="true" />收藏
            </UiButton>
            <UiButton v-if="!isDraft" variant="ghost" @click="copyLink"
              ><Link :size="18" aria-hidden="true" />复制链接</UiButton
            >
            <UiButton v-if="article.canEdit" variant="ghost" :to="`/editor/${article.id}`"
              ><PenLine :size="18" aria-hidden="true" />编辑</UiButton
            >
            <UiButton v-if="article.canDelete" variant="ghost" @click="removeArticle"
              ><Trash2 :size="18" aria-hidden="true" />删除</UiButton
            >
          </div>
        </footer>
      </article>

      <nav v-if="previous || next" class="siblings article" aria-label="上一篇和下一篇">
        <RouterLink v-if="previous" :to="`/articles/${previous.id}`" rel="prev">
          <small>上一篇</small><b>{{ previous.title }}</b>
        </RouterLink>
        <RouterLink v-if="next" class="next" :to="`/articles/${next.id}`" rel="next">
          <small>下一篇</small><b>{{ next.title }}</b>
        </RouterLink>
      </nav>

      <CommentSection
        class="article"
        :article-id="Number(article.id)"
        :article-author-id="Number(article.authorId)"
        :article-author-username="article.authorUsername || ''"
        :total-count="article.commentCount || 0"
        :interactive="!isDraft"
        @count-change="article = { ...article, commentCount: Math.max((article.commentCount || 0) + $event, 0) }"
      />

      <section v-if="related.data.value?.length" class="related" aria-labelledby="related-title">
        <h2 id="related-title">相关文章</h2>
        <ArticleGrid :articles="related.data.value" />
      </section>

      <ImageViewer v-model="viewing" :images="images" />
    </template>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { Bookmark, Heart, Link, PenLine, Trash2 } from '@lucide/vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { articleApi } from '../api'
import ArticleGrid from '../components/article/ArticleGrid.vue'
import TagLinks from '../components/article/TagLinks.vue'
import CommentSection from '../components/comment/CommentSection.vue'
import ImageViewer from '../components/ImageViewer.vue'
import MarkdownContent from '../components/MarkdownContent.vue'
import UiAvatar from '../components/ui/UiAvatar.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { confirm } from '../components/ui/confirm'
import { toast } from '../components/ui/toast'
import { useArticleActions } from '../composables/useArticleActions'
import { useAsync } from '../composables/useAsync'
import { usePageTitle } from '../composables/usePageTitle'
import { useSite } from '../composables/useSite'
import { useUser } from '../composables/useUser'
import { formatDate } from '../utils/date'
import { withoutTitleHeading } from '../utils/articleBody'
import { markdownHeadings, markdownImages } from '../utils/markdown'
import { mediaUrl } from '../utils/media'

const route = useRoute()
const router = useRouter()
const { userInfo } = useUser()
const { settings } = useSite()

const { data: article, loading, error, reload } = useAsync(articleApi.detail)
const related = useAsync(articleApi.related)
const { liking, bookmarking, toggleLike, toggleBookmark } = useArticleActions(article)
const viewing = ref(-1)

const isDraft = computed(() => article.value?.status === 'draft')
const isOwner = computed(() => userInfo.value && Number(article.value?.authorId) === Number(userInfo.value.id))
const previous = computed(() => article.value?.previous)
const next = computed(() => article.value?.next)
// 正文第一行又写了一遍标题时不重复显示
const body = computed(() => withoutTitleHeading(article.value?.content, article.value?.title))
const headings = computed(() => markdownHeadings(body.value))
const images = computed(() => markdownImages(body.value))

const copyLink = async () => {
  try {
    await navigator.clipboard.writeText(`${location.origin}/articles/${article.value.id}`)
    toast.success('链接已复制')
  } catch {
    toast.error('复制失败，请从地址栏复制')
  }
}

const removeArticle = async () => {
  const agreed = await confirm({
    title: '删除这篇文章？',
    text: '评论和喜欢也会一起删除，无法恢复。',
    action: '删除',
    danger: true,
  })
  if (!agreed) return
  try {
    await articleApi.remove(article.value.id)
    toast.success('文章已删除')
    router.replace(isOwner.value ? '/my' : '/')
  } catch {
    // 错误提示由 request.js 统一弹出
  }
}

usePageTitle(() => article.value?.title)
watch(
  () => route.params.id,
  (id) => {
    if (!id) return
    article.value = null
    viewing.value = -1
    reload(id)
    related.reload(id)
  },
  { immediate: true }
)
</script>

<style scoped>
.article {
  width: 100%;
  max-width: var(--column);
  margin-inline: auto;
}

.article-loading {
  padding-top: 56px;
}

.article-head {
  padding: 44px 0 32px;
}

.article-head h1 {
  font-size: var(--text-3xl);
}

.draft-note {
  width: fit-content;
  margin-bottom: 14px;
  padding: 4px 12px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent);
  font-size: var(--text-sm);
}

.byline {
  margin-top: 16px;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 16px;
  color: var(--ink-3);
  font-size: var(--text-sm);
}

.author {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--ink);
  font-weight: 500;
}

a.author:hover {
  color: var(--accent);
}

.toc {
  margin-bottom: 32px;
  padding: 16px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  display: grid;
  gap: 6px;
  background: var(--surface);
  color: var(--ink-2);
  font-size: 15px;
}

.toc a:hover {
  color: var(--accent);
}

.toc-3 {
  padding-left: 1.2em;
}

.toc-4 {
  padding-left: 2.4em;
}

.article-foot {
  margin-top: 40px;
  display: grid;
  gap: 24px;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.siblings {
  margin-top: 40px;
  padding: 24px 0;
  border-block: 1px solid var(--line);
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 24px;
}

.siblings a {
  min-width: 0;
  display: grid;
  gap: 2px;
}

.siblings small {
  color: var(--ink-3);
  font-size: var(--text-xs);
}

.siblings b {
  font-size: 15px;
  font-weight: 500;
}

.siblings a:hover b {
  color: var(--accent);
}

.siblings .next {
  grid-column: 2;
  text-align: right;
}

.comments {
  margin-top: 44px;
}

.related {
  margin-top: 64px;
}

.related h2 {
  margin-bottom: 18px;
  font-size: var(--text-xl);
}

/* 宽屏时目录放到正文右侧，跟随滚动 */
@media (min-width: 1200px) {
  .article {
    position: relative;
  }

  .toc {
    position: absolute;
    top: 0;
    bottom: 0;
    left: calc(100% + 40px);
    width: 180px;
    margin: 0;
    padding: 190px 0 0;
    border: 0;
    display: block;
    background: none;
    font-size: var(--text-sm);
    pointer-events: none;
  }

  .toc a {
    padding-block: 3px;
    display: block;
    pointer-events: auto;
  }
}

@media (max-width: 620px) {
  .article-head {
    padding: 24px 0 24px;
  }

  .actions > .btn {
    padding-inline: 12px;
  }
}
</style>
