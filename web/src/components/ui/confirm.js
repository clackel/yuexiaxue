import { shallowRef } from 'vue'

/** 当前等待确认的问题；由 ConfirmHost 显示 */
export const pendingConfirm = shallowRef(null)

/**
 * 询问用户，返回 Promise<boolean>。
 * confirm({ title, text, action: '删除', danger: true })
 */
export function confirm(options) {
  pendingConfirm.value?.resolve(false)
  return new Promise((resolve) => {
    pendingConfirm.value = {
      action: '确定',
      danger: false,
      text: '',
      ...options,
      resolve: (answer) => {
        pendingConfirm.value = null
        resolve(answer)
      },
    }
  })
}
