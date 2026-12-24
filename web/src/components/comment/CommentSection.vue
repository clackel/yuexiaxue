<template>
  <section class="comments" aria-labelledby="comments-title">
    <h2 id="comments-title">
      评论<span v-if="totalCount" class="comments-count">{{ totalCount }}</span>
    </h2>

    <p v-if="!interactive" class="comments-note">草稿发布后才能评论。</p>
    <form v-else-if="token" class="composer" @submit.prevent="submit">
      <p v-if="replyingTo" class="replying">
        回复 {{ replyingTo.nickname || '匿名用户' }}
        <button type="button" @click="replyingTo = null">取消</button>
      </p>
      <label class="sr-only" for="comment-input">评论内容</label>
      <MentionInput
        id="comment-input"
        ref="input"
        v-model="content"
        :options="mentionOptions"
        placeholder="写点什么，输入 @ 可以提到别人"
        @submit="submit"
      />
      <div class="composer-foot">
        <span class="meta">{{ content.length > 400 ? `${content.length} / 500` : '' }}</span>
        <UiButton type="submit" variant="primary" size="sm" :loading="submitting" :disabled="!content.trim()">
          发送
        </UiButton>
      </div>
    </form>
    <p v-else class="comments-note">
      <button type="button" @click="openAuth('login', route.fullPath)">登录</button>后可以评论和回复。
    </p>

    <UiSkeleton v-if="loading" :lines="3" />
    <p v-else-if="failed" class="comments-note">
      评论没有加载出来。<button type="button" @click="loadFirstPage">再试一次</button>
    </p>
    <ul v-else-if="comments.length" class="threads">
      <li v-for="comment in comments" :key="comment.id">
        <CommentItem
          v-bind="itemProps"
          :comment="comment"
          @like="like(comment)"
          @reply="reply(comment)"
          @remove="removeComment(comment)"
          @update="Object.assign(comment, $event)"
        />
        <ul v-if="comment.replies?.length" class="replies">
          <li v-for="item in comment.replies" :key="item.id">
            <CommentItem
              v-bind="itemProps"
              :comment="item"
              is-reply
              @like="like(item)"
              @remove="removeComment(item)"
              @update="Object.assign(item, $event)"
            />
          </li>
        </ul>
      </li>
    </ul>
    <div v-if="remaining > 0 && !loading" class="more">
      <UiButton size="sm" :loading="loadingMore" @click="loadNextPage">再看 {{ remaining }} 条</UiButton>
    </div>
  </section>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { commentApi } from '../../api'
import { useUser } from '../../composables/useUser'
import { mentionCandidates } from '../../utils/mention'
import UiButton from '../ui/UiButton.vue'
import UiSkeleton from '../ui/UiSkeleton.vue'
import { confirm } from '../ui/confirm'
import CommentItem from './CommentItem.vue'
import MentionInput from './MentionInput.vue'

const props = defineProps({
  articleId: { type: Number, required: true },
  articleAuthorId: { type: Number, default: null },
  // 文章作者用户名，作为 @ 候选之一
  articleAuthorUsername: { type: String, default: '' },
  // 含回复的总数，由父组件维护
  totalCount: { type: Number, default: 0 },
  interactive: { type: Boolean, default: true },
})
const emit = defineEmits(['count-change'])

const route = useRoute()
const { token, userInfo, openAuth } = useUser()

const comments = ref([])
const page = ref(0)
const topLevelTotal = ref(0)
const loading = ref(false)
const loadingMore = ref(false)
const failed = ref(false)
const content = ref('')
const replyingTo = ref(null)
const submitting = ref(false)
const input = ref(null)

const itemProps = computed(() => ({
  currentUserId: userInfo.value?.id ? Number(userInfo.value.id) : null,
  articleAuthorId: props.articleAuthorId,
  interactive: props.interactive,
}))
const remaining = computed(() => Math.max(topLevelTotal.value - comments.value.length, 0))
// @ 候选：文章作者和已加载的评论者，不含自己
const mentionOptions = computed(() =>
  mentionCandidates(
    [
      { username: props.articleAuthorUsername, nickname: '' },
      ...comments.value.flatMap((comment) => [comment, ...(comment.replies || [])]),
    ],
    userInfo.value?.username || ''
  )
)

const loadFirstPage = async () => {
  const articleId = props.articleId
  loading.value = true
  failed.value = false
  try {
    const data = await commentApi.page(articleId)
    // 等待期间切换到了别的文章
    if (articleId !== props.articleId) return
    comments.value = data.items || []
    topLevelTotal.value = data.total
    page.value = 1
  } catch {
    failed.value = true
  } finally {
    loading.value = false
  }
  // 从通知跳转过来时（#comment-123）定位到对应评论
  if (route.hash.startsWith('#comment-')) {
    await nextTick()
    document.getElementById(route.hash.slice(1))?.scrollIntoView({ block: 'center' })
  }
}

const loadNextPage = async () => {
  loadingMore.value = true
  try {
    const data = await commentApi.page(props.articleId, page.value + 1)
    // 刚发表的评论可能已经在列表末尾，按 id 去重
    const known = new Set(comments.value.map((comment) => comment.id))
    comments.value.push(...(data.items || []).filter((comment) => !known.has(comment.id)))
    topLevelTotal.value = data.total
    page.value += 1
  } catch {
    // 错误提示由 request.js 统一弹出
  } finally {
    loadingMore.value = false
  }
}

const loggedIn = () => {
  if (!token.value) openAuth('login', route.fullPath)
  return Boolean(token.value)
}

const submit = async () => {
  if (!content.value.trim() || submitting.value || !loggedIn()) return
  submitting.value = true
  try {
    const created = await commentApi.add({
      articleId: props.articleId,
      parentId: replyingTo.value?.id || null,
      content: content.value.trim(),
    })
    if (created.parentId) {
      const parent = comments.value.find((comment) => comment.id === created.parentId)
      if (parent) parent.replies = [...(parent.replies || []), created]
    } else {
      comments.value.push({ ...created, replies: created.replies || [] })
      topLevelTotal.value += 1
    }
    content.value = ''
    replyingTo.value = null
    emit('count-change', 1)
  } catch {
    // 错误提示由 request.js 统一弹出，保留输入内容
  } finally {
    submitting.value = false
  }
}

const reply = async (comment) => {
  if (!loggedIn()) return
  replyingTo.value = comment
  await nextTick()
  input.value?.focus()
}

const like = async (comment) => {
  if (!loggedIn()) return
  try {
    const data = await commentApi.toggleLike(comment.id)
    comment.likedByMe = data.liked
    comment.likeCount = data.likeCount
  } catch {
    // 错误提示由 request.js 统一弹出
  }
}

const removeComment = async (comment) => {
  const agreed = await confirm({
    title: '删除这条评论？',
    text: comment.replies?.length ? '下面的回复也会一起删除，无法恢复。' : '删除后无法恢复。',
    action: '删除',
    danger: true,
  })
  if (!agreed) return
  try {
    const data = await commentApi.remove(comment.id)
    if (comment.parentId) {
      const parent = comments.value.find((item) => item.id === comment.parentId)
      if (parent) parent.replies = parent.replies.filter((item) => item.id !== comment.id)
    } else {
      comments.value = comments.value.filter((item) => item.id !== comment.id)
      topLevelTotal.value = Math.max(topLevelTotal.value - 1, 0)
    }
    if (replyingTo.value?.id === comment.id) replyingTo.value = null
    emit('count-change', -(data?.deletedCount || 1))
  } catch {
    // 错误提示由 request.js 统一弹出
  }
}

watch(
  () => props.articleId,
  () => {
    comments.value = []
    topLevelTotal.value = 0
    replyingTo.value = null
    loadFirstPage()
  },
  { immediate: true }
)
</script>

<style scoped>
.comments {
  display: grid;
  gap: 24px;
}

.comments h2 {
  font-size: var(--text-xl);
}

.comments-count {
  margin-left: 8px;
  color: var(--ink-3);
  font-size: var(--text-md);
  font-weight: 400;
}

.comments-note {
  color: var(--ink-2);
}

.comments-note button,
.replying button {
  padding: 2px 4px;
  border: 0;
  background: none;
  color: var(--accent);
}

.comments-note button:hover,
.replying button:hover {
  text-decoration: underline;
}

.replying {
  margin-bottom: 6px;
  color: var(--ink-2);
  font-size: var(--text-sm);
}

.composer-foot {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.threads {
  display: grid;
  gap: 24px;
}

.replies {
  margin: 16px 0 0 50px;
  display: grid;
  gap: 16px;
}

.more {
  text-align: center;
}

@media (max-width: 620px) {
  .replies {
    margin-left: 26px;
  }
}
</style>
