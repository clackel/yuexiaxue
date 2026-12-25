import { computed, reactive, ref, shallowRef, watch } from 'vue'
import { articleApi } from '../api'
import { validateArticleDraft } from '../utils/articleValidation'
import { clearLocalDraft, readLocalDraft, saveLocalDraft } from '../utils/localDraft'
import { withoutPlaceholders } from '../utils/markdownEdit'
import { errorText } from '../utils/request'

const LOCAL_DELAY_MS = 1000
const SERVER_DELAY_MS = 5000

const emptyForm = () => ({ title: '', content: '', tags: [], excerpt: '', cover: '' })
const formOf = (article) => ({
  title: article.title || '',
  content: article.content || '',
  tags: [...(article.tags || [])],
  excerpt: article.customExcerpt || '',
  cover: article.customCover || '',
})

/**
 * 编辑器的数据和保存逻辑。
 * 任何修改都会很快存到这台设备；草稿停笔几秒后再存到服务器，已发布的文章只在点“保存”时更新，
 * 不会把写到一半的内容放到线上。
 */
export function useEditor(userId) {
  const form = reactive(emptyForm())
  const article = shallowRef(null)
  // local 只存在本机；saving / saved 指服务器；failed 没存上去；conflict 别处改过
  const saveState = ref('')
  const saveError = ref('')
  const restored = ref(null)
  const saved = ref(JSON.stringify(form))

  let baseUpdateTime = null
  let localTimer = 0
  let serverTimer = 0
  let queue = Promise.resolve()
  let ready = false

  const id = computed(() => article.value?.id ?? null)
  const isPublished = computed(() => article.value?.status === 'published')
  const snapshot = () => JSON.stringify({ ...form, content: withoutPlaceholders(form.content) })
  const isDirty = computed(() => snapshot() !== saved.value)
  const isBlank = () => !form.title.trim() && !form.content.trim()

  const stopTimers = () => {
    clearTimeout(localTimer)
    clearTimeout(serverTimer)
  }

  const saveLocal = () => {
    clearTimeout(localTimer)
    if (!ready || !isDirty.value) return
    if (!id.value && isBlank()) {
      clearLocalDraft(userId.value, null)
      return
    }
    const stored = saveLocalDraft(userId.value, id.value, { ...JSON.parse(snapshot()), baseUpdateTime })
    if (stored && !['saving', 'conflict', 'failed'].includes(saveState.value)) saveState.value = 'local'
  }

  /** 载入服务器上的版本；本机有没存上去的修改时接着用本机的 */
  const load = async (articleId) => {
    ready = false
    stopTimers()
    const loaded = articleId ? await articleApi.detail(articleId) : null
    if (loaded && !loaded.canEdit) throw new Error('只能编辑自己的文章')
    article.value = loaded
    Object.assign(form, loaded ? formOf(loaded) : emptyForm())
    saved.value = snapshot()
    baseUpdateTime = loaded?.updateTime ?? null
    saveState.value = ''
    restored.value = null

    const local = readLocalDraft(userId.value, id.value)
    if (local) {
      const { baseUpdateTime: base, ...content } = local.form
      if (JSON.stringify({ ...emptyForm(), ...content }) === saved.value) {
        clearLocalDraft(userId.value, id.value)
      } else {
        Object.assign(form, content)
        restored.value = local.savedAt
        saveState.value = loaded && base !== baseUpdateTime ? 'conflict' : 'local'
      }
    }
    ready = true
  }

  const send = async (status) => {
    const sent = snapshot()
    const { title, content, tags, excerpt, cover } = JSON.parse(sent)
    const body = { title: title.trim(), content, tags, excerpt, cover, status, baseUpdateTime }
    saveState.value = 'saving'
    try {
      const options = { silent: true }
      const localId = id.value
      const result = localId ? await articleApi.update(localId, body, options) : await articleApi.create(body, options)
      article.value = result
      baseUpdateTime = result.updateTime
      saved.value = sent
      clearLocalDraft(userId.value, localId)
      saveState.value = 'saved'
      restored.value = null
      // 保存期间又写了新内容
      if (isDirty.value) schedule()
      return result
    } catch (error) {
      saveState.value = error.response?.status === 409 ? 'conflict' : 'failed'
      saveError.value = errorText(error)
      saveLocal()
      throw error
    }
  }

  /** 保存请求一个接一个地发，避免新文章被创建两次 */
  const save = (status) => {
    clearTimeout(serverTimer)
    const task = queue.then(() => send(status))
    queue = task.catch(() => {})
    return task
  }

  const autoSave = () => {
    clearTimeout(serverTimer)
    if (isPublished.value || saveState.value === 'conflict' || !isDirty.value || !form.title.trim()) return
    if (validateArticleDraft({ ...form, status: 'draft' })) return
    save('draft').catch(() => {})
  }

  function schedule() {
    stopTimers()
    localTimer = setTimeout(saveLocal, LOCAL_DELAY_MS)
    if (!isPublished.value) serverTimer = setTimeout(autoSave, SERVER_DELAY_MS)
  }

  /** 离开页面前调用：先存本机，草稿顺便存到服务器 */
  const flush = () => {
    stopTimers()
    saveLocal()
    autoSave()
  }

  /** 冲突时用自己这份覆盖别处的修改 */
  const keepMine = async () => {
    const latest = await articleApi.detail(id.value)
    baseUpdateTime = latest.updateTime
    article.value = latest
    saveState.value = 'local'
    if (!isPublished.value) autoSave()
  }

  /** 放弃没有存上去的修改，回到服务器上的版本 */
  const discard = async () => {
    stopTimers()
    clearLocalDraft(userId.value, id.value)
    await load(id.value)
  }

  watch(form, () => ready && isDirty.value && schedule(), { deep: true })

  return {
    form,
    article,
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
    dispose: stopTimers,
  }
}
