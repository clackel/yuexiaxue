import { ref, watch } from 'vue'

/** 保存在这台设备浏览器里的数据，按 JSON 存取；数据损坏时使用默认值 */
export function useStored(key, fallback, isValid = () => true) {
  const storageKey = `yuexiaxue-tool-${key}`
  let initial = fallback
  try {
    const stored = JSON.parse(localStorage.getItem(storageKey))
    if (stored !== null && isValid(stored)) initial = stored
  } catch {
    // 使用默认值
  }
  const value = ref(initial)
  watch(
    value,
    (next) => {
      try {
        localStorage.setItem(storageKey, JSON.stringify(next))
      } catch {
        // 存储已满或被禁用时，本次使用不受影响
      }
    },
    { deep: true }
  )
  return value
}
