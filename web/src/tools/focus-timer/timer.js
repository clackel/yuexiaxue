export function formatClock(milliseconds) {
  const seconds = Math.max(0, Math.ceil(milliseconds / 1000))
  return `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`
}

/** 每四轮专注后休息久一点 */
export function nextMode(mode, finishedRounds) {
  if (mode !== 'focus') return 'focus'
  return finishedRounds % 4 === 0 ? 'long' : 'short'
}
