import { onMounted, ref } from 'vue'
import { confirm } from '../../components/ui/confirm'
import { toast } from '../../components/ui/toast'
import { useAsync } from '../../composables/useAsync'

/** 后台各分区共用：加载列表，执行操作（可先确认），成功后提示并刷新 */
export function useAdminList(loader) {
  const list = useAsync(loader)
  const busy = ref(false)

  const act = async (action, { ask, done } = {}) => {
    if (busy.value || (ask && !(await confirm(ask)))) return undefined
    busy.value = true
    try {
      const result = await action()
      if (done) toast.success(done)
      await list.reload()
      return result ?? true
    } catch {
      // 错误提示由 request.js 统一弹出
      return undefined
    } finally {
      busy.value = false
    }
  }

  onMounted(list.reload)
  return { ...list, busy, act }
}
