import { ref, shallowRef } from 'vue'

/**
 * 加载数据的通用状态：data / loading / error / reload。
 * 连续触发时只采用最后一次的结果，避免旧请求覆盖新请求。
 */
export function useAsync(loader) {
  const data = shallowRef(null)
  const loading = ref(false)
  const error = shallowRef(null)
  let latest = 0

  const reload = async (...args) => {
    const current = ++latest
    loading.value = true
    error.value = null
    try {
      const result = await loader(...args)
      if (current === latest) data.value = result
      return result
    } catch (cause) {
      if (current === latest) error.value = cause
      return null
    } finally {
      if (current === latest) loading.value = false
    }
  }

  return { data, loading, error, reload }
}
