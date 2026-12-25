export const RESET_AFTER_MS = 2500
const MAX_TAPS = 24

/** 加入一次点击；停顿太久就重新开始 */
export function addTap(taps, now) {
  const fresh = taps.length && now - taps.at(-1) > RESET_AFTER_MS ? [] : taps
  return [...fresh, now].slice(-MAX_TAPS)
}

/** 用最小二乘拟合点击时刻，比只看首尾两次更不怕个别点歪；少于 3 次返回 null */
export function tempoFrom(taps) {
  const n = taps.length
  if (n < 3) return null
  const meanIndex = (n - 1) / 2
  const meanTime = taps.reduce((sum, time) => sum + time, 0) / n
  let covariance = 0
  let variance = 0
  taps.forEach((time, index) => {
    covariance += (index - meanIndex) * (time - meanTime)
    variance += (index - meanIndex) ** 2
  })
  const interval = covariance / variance
  return interval > 0 ? 60000 / interval : null
}
