<template>
  <div :id="`comment-${comment.id}`" class="comment">
    <UiAvatar :src="mediaUrl(comment.avatar)" :name="comment.nickname || ''" :size="isReply ? 30 : 38" />
    <div class="comment-main">
      <header class="comment-head">
        <span v-if="comment.userDeleted" class="comment-name">{{ comment.nickname }}</span>
        <RouterLink v-else class="comment-name" :to="`/users/${comment.userId}`">
          {{ comment.nickname || '匿名用户' }}
        </RouterLink>
        <span v-if="Number(comment.userId) === articleAuthorId" class="comment-author">作者</span>
        <time class="meta" :datetime="comment.createTime">{{ formatDateTime(comment.createTime) }}</time>
        <span v-if="comment.updateTime" class="meta" :title="`编辑于 ${formatDateTime(comment.updateTime)}`"
          >已编辑</span
        >
      </header>

      <form v-if="editing" class="comment-edit" @submit.prevent="save">
        <label class="sr-only" :for="`edit-${comment.id}`">编辑评论</label>
        <textarea
          :id="`edit-${comment.id}`"
          v-model="draft"
          class="input"
          rows="3"
          maxlength="500"
          @keydown.ctrl.enter="save"
          @keydown.meta.enter="save"
        />
        <div class="comment-edit-actions">
          <UiButton size="sm" @click="editing = false">取消</UiButton>
          <UiButton size="sm" type="submit" variant="primary" :loading="saving" :disabled="!draft.trim()"
            >保存</UiButton
          >
        </div>
      </form>
      <template v-else>
        <p class="comment-text">
          <template v-for="(segment, index) in segments" :key="index">
            <RouterLink v-if="segment.type === 'mention'" class="comment-mention" :to="`/users/${segment.user.id}`">{{
              segment.text
            }}</RouterLink>
            <template v-else>{{ segment.text }}</template>
          </template>
        </p>
        <div class="comment-actions">
          <button type="button" :aria-pressed="comment.likedByMe" :disabled="!interactive" @click="$emit('like')">
            <Heart :size="15" :fill="comment.likedByMe ? 'currentColor' : 'none'" aria-hidden="true" />
            {{ comment.likeCount || '' }}<span class="sr-only">喜欢</span>
          </button>
          <button v-if="!isReply && interactive" type="button" @click="$emit('reply')">回复</button>
          <button v-if="mine" type="button" @click="edit">编辑</button>
          <button v-if="canDelete" type="button" @click="$emit('remove')">删除</button>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { Heart } from '@lucide/vue'
import { commentApi } from '../../api'
import { formatDateTime } from '../../utils/date'
import { mediaUrl } from '../../utils/media'
import { splitMentions } from '../../utils/mention'
import UiAvatar from '../ui/UiAvatar.vue'
import UiButton from '../ui/UiButton.vue'

const props = defineProps({
  comment: { type: Object, required: true },
  isReply: { type: Boolean, default: false },
  currentUserId: { type: Number, default: null },
  articleAuthorId: { type: Number, default: null },
  // 草稿下的评论只展示、不允许互动
  interactive: { type: Boolean, default: true },
})
const emit = defineEmits(['like', 'reply', 'remove', 'update'])

const editing = ref(false)
const saving = ref(false)
const draft = ref('')

const segments = computed(() => splitMentions(props.comment.content, props.comment.mentions))
const mine = computed(() => props.currentUserId !== null && Number(props.comment.userId) === props.currentUserId)
// 评论者本人或文章作者可以删除
const canDelete = computed(
  () => mine.value || (props.currentUserId !== null && props.articleAuthorId === props.currentUserId)
)

const edit = () => {
  draft.value = props.comment.content
  editing.value = true
}

const save = async () => {
  const content = draft.value.trim()
  if (!content || saving.value) return
  if (content === props.comment.content) {
    editing.value = false
    return
  }
  saving.value = true
  try {
    const updated = await commentApi.update(props.comment.id, content)
    emit('update', { content: updated.content, updateTime: updated.updateTime, mentions: updated.mentions || [] })
    editing.value = false
  } catch {
    // 错误提示由 request.js 统一弹出，保留输入内容
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.comment {
  display: flex;
  gap: 12px;
}

.comment:target {
  margin: -10px;
  padding: 10px;
  border-radius: var(--radius);
  background: var(--accent-soft);
}

.comment-main {
  min-width: 0;
  flex: 1;
}

.comment-head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 0 8px;
}

.comment-name {
  font-size: 15px;
  font-weight: 600;
}

a.comment-name:hover {
  color: var(--accent);
}

.comment-author {
  padding: 0 7px;
  border-radius: 5px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 12px;
}

.comment-text {
  margin-top: 2px;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.comment-mention {
  color: var(--accent);
}

.comment-actions {
  margin: 2px 0 0 -8px;
  display: flex;
}

.comment-actions button {
  min-height: 32px;
  padding: 0 8px;
  border: 0;
  border-radius: 6px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  background: none;
  color: var(--ink-3);
  font-size: var(--text-xs);
}

.comment-actions button:hover:not(:disabled),
.comment-actions button[aria-pressed='true'] {
  color: var(--accent);
}

.comment-edit {
  margin-top: 6px;
}

.comment-edit-actions {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
