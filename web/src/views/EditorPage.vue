<template>
  <div class="page editor-page">
    <UiSkeleton v-if="loading" class="editor-loading" :lines="8" />
    <UiEmpty v-else-if="loadError" heading :text="loadError">
      <UiButton to="/my">回到我的文章</UiButton>
    </UiEmpty>

    <form v-else @submit.prevent="publish">
      <header class="editor-head">
        <h1 class="sr-only">{{ isPublished ? '修改文章' : '写文章' }}</h1>
        <p class="status" role="status">
          <component :is="status.icon" v-if="status.icon" :size="16" aria-hidden="true" />{{ status.text }}
        </p>
        <UiButton v-if="!isPublished" :disabled="busy" @click="saveDraft">存草稿</UiButton>
        <UiButton type="submit" variant="primary" :loading="publishing">{{
          isPublished ? '保存修改' : '发布'
        }}</UiButton>
      </header>

      <div v-if="saveState === 'conflict'" class="notice notice--warn" role="alert">
        <p>这篇文章在别处被改过，你这里也有没保存的修改。</p>
        <UiButton size="sm" @click="useLatest">放弃我的，看最新版本</UiButton>
        <UiButton size="sm" @click="keepMine">用我这份覆盖</UiButton>
      </div>
      <div v-else-if="restored" class="notice">
        <p>已恢复 {{ formatAgo(restored) }}没保存的内容。</p>
        <UiButton size="sm" variant="ghost" @click="dropRestored">不要了</UiButton>
      </div>

      <label class="sr-only" for="article-title">标题</label>
      <input
        id="article-title"
        v-model="form.title"
        class="title"
        :maxlength="ARTICLE_TITLE_LIMIT"
        placeholder="标题"
        autocomplete="off"
        @keydown.enter.prevent
      />
      <TagInput v-model="form.tags" class="tag-input" />

      <MarkdownEditor ref="editor" v-model="form.content" />

      <details class="extra" :open="Boolean(form.excerpt || form.cover)">
        <summary>摘要和封面（选填）</summary>
        <div class="extra-body">
          <div class="field">
            <label for="article-excerpt">摘要</label>
            <textarea
              id="article-excerpt"
              v-model="form.excerpt"
              class="input"
              rows="2"
              maxlength="200"
              placeholder="不填时自动取正文开头，会显示在列表和分享预览里"
            />
          </div>
          <CoverPicker v-model="form.cover" :content="form.content" />
        </div>
      </details>

      <p v-if="isPublished" class="meta below">
        这篇已经公开，修改要点“保存修改”才会生效。
        <button type="button" class="link" @click="unpublish">撤回成草稿</button>
      </p>
    </form>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Check, CloudOff, HardDrive, LoaderCircle, TriangleAlert } from '@lucide/vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import CoverPicker from '../components/editor/CoverPicker.vue'
import MarkdownEditor from '../components/editor/MarkdownEditor.vue'
import TagInput from '../components/editor/TagInput.vue'
import UiButton from '../components/ui/UiButton.vue'
import UiEmpty from '../components/ui/UiEmpty.vue'
import UiSkeleton from '../components/ui/UiSkeleton.vue'
import { confirm } from '../components/ui/confirm'
import { toast } from '../components/ui/toast'
import { useEditor } from '../composables/useEditor'
import { usePageTitle } from '../composables/usePageTitle'
import { useUser } from '../composables/useUser'
import { ARTICLE_TITLE_LIMIT, validateArticleDraft } from '../utils/articleValidation'
import { formatAgo } from '../utils/date'
import { errorText } from '../utils/request'

const route = useRoute()
const router = useRouter()
const { userInfo, refreshMe } = useUser()
const editorState = useEditor(computed(() => userInfo.value?.id))
const {
  form,
  id,
  isPublished,
  isDirty,
  saveState,
  saveError,
  restored,
  load,
  save,
  flush,
  keepMine,
  discard,
  dispose,
} = editorState

const editor = ref(null)
const loading = ref(true)
const loadError = ref('')
const publishing = ref(false)
const busy = computed(() => publishing.value || saveState.value === 'saving')

const status = computed(() => {
  switch (saveState.value) {
    case 'saving':
      return { icon: LoaderCircle, text: '正在保存' }
    case 'saved':
      return { icon: Check, text: isPublished.value ? '已保存' : '草稿已保存' }
    case 'local':
      return { icon: HardDrive, text: '已存在这台设备上' }
    case 'failed':
      return { icon: CloudOff, text: `没有保存成功：${saveError.value}。内容还在这台设备上` }
    case 'conflict':
      return { icon: TriangleAlert, text: '需要你选一个版本' }
    default:
      return { text: id.value ? '' : '写的内容会自动保存' }
  }
})

const open = async () => {
  loading.value = true
  loadError.value = ''
  try {
    if (!userInfo.value) await refreshMe()
    await load(Number(route.params.id) || null)
  } catch (error) {
    loadError.value = error.response ? '没有找到这篇文章，可能已经删除' : error.message
  } finally {
    loading.value = false
  }
}

const submit = async (target) => {
  if (editor.value?.uploading) return toast.info('图片还在上传，等一下再试')
  const problem = validateArticleDraft({ ...form, status: target })
  if (problem) return toast.error(problem)
  try {
    return await save(target)
  } catch (error) {
    if (saveState.value !== 'conflict') toast.error(errorText(error))
  }
}

const saveDraft = async () => (await submit('draft')) && toast.success('草稿已保存')

const publish = async () => {
  if (publishing.value) return
  publishing.value = true
  const updating = isPublished.value
  const article = await submit('published')
  publishing.value = false
  if (!article) return
  toast.success(updating ? '修改已保存' : '发布了')
  router.replace(`/articles/${article.id}`)
}

const unpublish = async () => {
  const agreed = await confirm({
    title: '撤回成草稿？',
    text: '别人将看不到这篇文章，评论会保留，重新发布后日期会变成发布那天。',
    action: '撤回',
  })
  if (agreed && (await submit('draft'))) toast.success('已撤回，现在只有你能看到')
}

const dropRestored = async () => {
  const agreed = await confirm({ title: '放弃没保存的内容？', text: '放弃后无法找回。', action: '放弃', danger: true })
  if (agreed) await discard()
}
const useLatest = async () => {
  const agreed = await confirm({
    title: '放弃你这份修改？',
    text: '会换成服务器上的最新版本，你这里没保存的内容无法找回。',
    action: '放弃我的',
    danger: true,
  })
  if (agreed) await discard()
}

const onKeydown = (event) => {
  if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 's') return
  event.preventDefault()
  if (busy.value) return
  if (isPublished.value) toast.info('这篇已经公开，点“保存修改”才会更新')
  else saveDraft()
}
const onHide = () => document.visibilityState === 'hidden' && flush()

usePageTitle(() => (isPublished.value ? '修改文章' : '写文章'))
// 新文章第一次存到服务器后换成它自己的地址，刷新后还是同一篇
watch(id, (value) => value && Number(route.params.id) !== value && router.replace(`/editor/${value}`))
watch(
  () => route.params.id,
  (value) => (Number(value) || null) !== id.value && open()
)
onBeforeRouteLeave(() => {
  flush()
  if (isPublished.value && isDirty.value) toast.info('没保存的修改留在这台设备上，下次打开会恢复')
})
onMounted(() => {
  open()
  window.addEventListener('keydown', onKeydown)
  document.addEventListener('visibilitychange', onHide)
  window.addEventListener('pagehide', flush)
})
onBeforeUnmount(() => {
  dispose()
  window.removeEventListener('keydown', onKeydown)
  document.removeEventListener('visibilitychange', onHide)
  window.removeEventListener('pagehide', flush)
})
</script>

<style scoped>
.editor-page {
  padding-top: 8px;
  padding-bottom: 48px;
}

.editor-loading {
  padding-top: 40px;
}

.editor-head {
  position: sticky;
  z-index: 10;
  top: var(--nav-height);
  padding: 10px 0;
  display: flex;
  align-items: center;
  gap: 10px;
  background: var(--bg);
}

.status {
  min-width: 0;
  margin-right: auto;
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--ink-3);
  font-size: var(--text-sm);
}

.status svg {
  flex: none;
}

.notice {
  margin-bottom: 12px;
  padding: 8px 14px;
  border-radius: var(--radius-sm);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  background: var(--accent-soft);
  font-size: var(--text-sm);
}

.notice p {
  margin-right: auto;
}

.notice--warn {
  background: var(--danger-soft);
}

.title {
  width: 100%;
  padding: 8px 0;
  border: 0;
  background: none;
  font-size: var(--text-3xl);
  font-weight: 600;
  line-height: 1.35;
}

.title::placeholder {
  color: var(--ink-3);
}

.title:focus-visible {
  box-shadow: none;
}

.tag-input {
  margin: 8px 0 16px;
}

.extra {
  margin-top: 16px;
}

.extra summary {
  width: fit-content;
  padding: 6px 0;
  color: var(--ink-2);
  font-size: var(--text-sm);
  cursor: pointer;
}

.extra-body {
  padding-top: 8px;
  display: grid;
  gap: 18px;
}

.below {
  margin-top: 16px;
}

.link {
  padding: 4px;
  border: 0;
  background: none;
  color: var(--accent);
}

.link:hover {
  text-decoration: underline;
}
</style>
