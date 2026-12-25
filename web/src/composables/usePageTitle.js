import { toValue, watchEffect } from 'vue'

export const SITE_NAME = '月下雪'

/** 设置浏览器标签标题，title 可以是 ref 或函数；为空时只显示站名 */
export function usePageTitle(title) {
  watchEffect(() => {
    const text = toValue(title)
    document.title = text ? `${text} - ${SITE_NAME}` : SITE_NAME
  })
}
