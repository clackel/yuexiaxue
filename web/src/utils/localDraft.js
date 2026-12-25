const PREFIX = 'yuexiaxue-draft'
const KEEP_MS = 30 * 24 * 3600 * 1000

const keyOf = (userId, articleId) => `${PREFIX}:${userId}:${articleId || 'new'}`

/** 存到这台设备上，返回是否成功（空间不足或浏览器禁用存储时会失败） */
export function saveLocalDraft(userId, articleId, form, now = Date.now()) {
  try {
    localStorage.setItem(keyOf(userId, articleId), JSON.stringify({ form, savedAt: now }))
    return true
  } catch {
    return false
  }
}

export function readLocalDraft(userId, articleId, now = Date.now()) {
  try {
    const draft = JSON.parse(localStorage.getItem(keyOf(userId, articleId)))
    return draft?.form && now - draft.savedAt < KEEP_MS ? draft : null
  } catch {
    return null
  }
}

export function clearLocalDraft(userId, articleId) {
  localStorage.removeItem(keyOf(userId, articleId))
}
