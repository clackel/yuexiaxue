function parse(value) {
  if (!value) return null
  // “2026-10-29 00:05:35” 在部分浏览器里无法直接解析，换成 ISO 写法
  const normalized = typeof value === 'string' && !value.includes('T') ? value.replace(' ', 'T') : value
  const date = new Date(normalized)
  return Number.isNaN(date.getTime()) ? null : date
}

const format = (value, options) => parse(value)?.toLocaleString('zh-CN', options) ?? '未知时间'

export function formatDate(value) {
  return format(value, { year: 'numeric', month: 'long', day: 'numeric' })
}

/** 今年的日期省略年份 */
export function formatShortDate(value) {
  const sameYear = parse(value)?.getFullYear() === new Date().getFullYear()
  return format(value, { year: sameYear ? undefined : 'numeric', month: 'long', day: 'numeric' })
}

export function formatDateTime(value) {
  return format(value, { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })
}

/** 刚刚、3 分钟前、2 小时前，更早的显示日期 */
export function formatAgo(value, now = Date.now()) {
  const date = parse(value)
  if (!date) return '未知时间'
  const minutes = Math.floor((now - date.getTime()) / 60000)
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  if (minutes < 24 * 60) return `${Math.floor(minutes / 60)} 小时前`
  return formatShortDate(value)
}
