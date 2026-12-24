import { reactive } from 'vue'

const DURATION_MS = 3200

export const toasts = reactive([])
let nextId = 1

function show(type, text) {
  if (!text) return
  // 同样的提示不重复堆叠
  const existing = toasts.find((item) => item.text === text)
  if (existing) dismiss(existing.id)
  const id = nextId++
  toasts.push({ id, type, text: String(text) })
  setTimeout(() => dismiss(id), type === 'error' ? DURATION_MS * 1.6 : DURATION_MS)
}

export function dismiss(id) {
  const index = toasts.findIndex((item) => item.id === id)
  if (index >= 0) toasts.splice(index, 1)
}

export const toast = {
  success: (text) => show('success', text),
  error: (text) => show('error', text),
  info: (text) => show('info', text),
}
