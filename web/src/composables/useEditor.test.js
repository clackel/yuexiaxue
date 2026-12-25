import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick, ref } from 'vue'
import { articleApi } from '../api'
import { readLocalDraft } from '../utils/localDraft'
import { useEditor } from './useEditor'

vi.mock('../api', () => ({ articleApi: { detail: vi.fn(), create: vi.fn(), update: vi.fn() } }))

const user = ref(7)
const stored = (changes) => ({
  id: 12,
  title: '标题',
  content: '正文',
  tags: [],
  status: 'draft',
  updateTime: 'T1',
  canEdit: true,
  ...changes,
})
const type = async (editor, changes) => {
  Object.assign(editor.form, changes)
  await nextTick()
}

beforeEach(() => vi.useFakeTimers())
afterEach(() => {
  vi.useRealTimers()
  vi.resetAllMocks()
  localStorage.clear()
})

describe('Editor saving', () => {
  it('stores new writing locally first, then creates a single server draft', async () => {
    const editor = useEditor(user)
    await editor.load(null)
    articleApi.create.mockResolvedValue(stored())
    articleApi.update.mockResolvedValue(stored({ updateTime: 'T2' }))

    await type(editor, { title: '标题', content: '正文' })
    await vi.advanceTimersByTimeAsync(1000)
    expect(editor.saveState.value).toBe('local')
    expect(readLocalDraft(7, null).form.title).toBe('标题')
    expect(articleApi.create).not.toHaveBeenCalled()

    await vi.advanceTimersByTimeAsync(4000)
    expect(editor.id.value).toBe(12)
    expect(editor.saveState.value).toBe('saved')
    expect(readLocalDraft(7, null)).toBeNull()

    await type(editor, { content: '正文更多' })
    await vi.advanceTimersByTimeAsync(5000)
    expect(articleApi.create).toHaveBeenCalledTimes(1)
    expect(articleApi.update.mock.calls[0][1]).toMatchObject({ content: '正文更多', baseUpdateTime: 'T1' })
  })

  it('never updates a published article on its own', async () => {
    articleApi.detail.mockResolvedValue(stored({ status: 'published' }))
    const editor = useEditor(user)
    await editor.load(12)

    await type(editor, { content: '改到一半' })
    await vi.advanceTimersByTimeAsync(60_000)
    editor.flush()

    expect(articleApi.update).not.toHaveBeenCalled()
    expect(readLocalDraft(7, 12).form.content).toBe('改到一半')
  })

  it('restores unsaved writing and lets it be discarded', async () => {
    articleApi.detail.mockResolvedValue(stored({ status: 'published' }))
    const first = useEditor(user)
    await first.load(12)
    await type(first, { content: '改到一半' })
    first.flush()

    const second = useEditor(user)
    await second.load(12)
    expect(second.form.content).toBe('改到一半')
    expect(second.restored.value).toBeTruthy()
    expect(second.saveState.value).toBe('local')

    await second.discard()
    expect(second.form.content).toBe('正文')
    expect(readLocalDraft(7, 12)).toBeNull()
  })

  it('asks before overwriting changes made elsewhere', async () => {
    articleApi.detail.mockResolvedValue(stored())
    const editor = useEditor(user)
    await editor.load(12)
    articleApi.update.mockRejectedValueOnce({ response: { status: 409, data: { message: '这篇文章在别处被改过' } } })

    await type(editor, { content: '我的修改' })
    await vi.advanceTimersByTimeAsync(5000)
    expect(editor.saveState.value).toBe('conflict')
    await type(editor, { content: '我的修改二' })
    await vi.advanceTimersByTimeAsync(20_000)
    expect(articleApi.update).toHaveBeenCalledTimes(1)

    articleApi.detail.mockResolvedValue(stored({ content: '别处的', updateTime: 'T9' }))
    articleApi.update.mockResolvedValue(stored({ updateTime: 'T10' }))
    await editor.keepMine()
    await vi.advanceTimersByTimeAsync(0)
    expect(articleApi.update.mock.calls[1][1]).toMatchObject({ content: '我的修改二', baseUpdateTime: 'T9' })
  })

  it('keeps the text and retries after a failed save', async () => {
    const editor = useEditor(user)
    await editor.load(null)
    articleApi.create.mockRejectedValueOnce(new Error('Network Error')).mockResolvedValue(stored())

    await type(editor, { title: '标题' })
    await vi.advanceTimersByTimeAsync(5000)
    expect(editor.saveState.value).toBe('failed')
    expect(readLocalDraft(7, null).form.title).toBe('标题')

    await type(editor, { content: '接着写' })
    await vi.advanceTimersByTimeAsync(5000)
    expect(editor.saveState.value).toBe('saved')
  })
})
