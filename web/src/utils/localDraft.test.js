import { afterEach, describe, expect, it, vi } from 'vitest'
import { clearLocalDraft, readLocalDraft, saveLocalDraft } from './localDraft'

afterEach(() => {
  localStorage.clear()
  vi.restoreAllMocks()
})

describe('Local draft copies', () => {
  it('keeps each article and each account apart', () => {
    saveLocalDraft(1, null, { title: '新文章' })
    saveLocalDraft(1, 12, { title: '旧文章' })

    expect(readLocalDraft(1, null).form.title).toBe('新文章')
    expect(readLocalDraft(1, 12).form.title).toBe('旧文章')
    expect(readLocalDraft(2, 12)).toBeNull()

    clearLocalDraft(1, 12)
    expect(readLocalDraft(1, 12)).toBeNull()
  })

  it('forgets copies older than a month and ignores broken data', () => {
    saveLocalDraft(1, 3, { title: 'x' }, 0)
    expect(readLocalDraft(1, 3, 31 * 24 * 3600 * 1000)).toBeNull()
    localStorage.setItem('yuexiaxue-draft:1:4', '{broken')
    expect(readLocalDraft(1, 4)).toBeNull()
  })

  it('reports when the browser refuses to store', () => {
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('QuotaExceededError')
    })
    expect(saveLocalDraft(1, 3, { title: 'x' })).toBe(false)
  })
})
