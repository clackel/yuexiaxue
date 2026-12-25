// 月相。按日月黄经差计算（Meeus 简化项），误差在一小时以内，足够显示“今天的月亮”。

const RAD = Math.PI / 180
const DAY_MS = 86400000
const sin = (degrees) => Math.sin(degrees * RAD)

export const PRINCIPAL_PHASES = ['新月', '上弦月', '满月', '下弦月']
const BETWEEN_PHASES = ['蛾眉月', '盈凸月', '亏凸月', '残月']

/** 0 = 新月，0.25 = 上弦，0.5 = 满月，0.75 = 下弦 */
export function moonPhase(date = new Date()) {
  const d = date.getTime() / DAY_MS + 2440587.5 - 2451545
  const g = 357.529 + 0.98560028 * d
  const sun = 280.459 + 0.98564736 * d + 1.915 * sin(g) + 0.02 * sin(2 * g)
  const m = 134.963 + 13.064993 * d
  const f = 93.272 + 13.22935 * d
  const e = 297.85 + 12.190749 * d
  const moon =
    218.316 +
    13.176396 * d +
    6.289 * sin(m) +
    1.274 * sin(2 * e - m) +
    0.658 * sin(2 * e) +
    0.214 * sin(2 * m) -
    0.186 * sin(g) -
    0.114 * sin(2 * f) +
    0.059 * sin(2 * e - 2 * m) +
    0.057 * sin(2 * e - g - m) +
    0.053 * sin(2 * e + m) +
    0.046 * sin(2 * e - g) +
    0.041 * sin(m - g) -
    0.035 * sin(e) -
    0.031 * sin(m + g)
  const angle = (((moon - sun) % 360) + 360) % 360
  return angle / 360
}

/** 当天（本地时间）是否发生新月、上弦、满月、下弦；没有返回空字符串 */
export function principalPhaseOn(date) {
  const start = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  const end = new Date(date.getFullYear(), date.getMonth(), date.getDate() + 1)
  const from = moonPhase(start) * 4
  let to = moonPhase(end) * 4
  if (to < from) to += 4
  const next = Math.ceil(from)
  return next < to ? PRINCIPAL_PHASES[next % 4] : ''
}

export function moonName(date = new Date()) {
  return principalPhaseOn(date) || BETWEEN_PHASES[Math.floor(moonPhase(date) * 4) % 4]
}

/** 被照亮的比例，0 到 1 */
export function moonIllumination(phase) {
  return (1 - Math.cos(2 * Math.PI * phase)) / 2
}

/** 亮面的 SVG 路径，以 (c, c) 为圆心、r 为半径 */
export function moonPath(phase, r, c) {
  const waxing = phase <= 0.5
  const terminator = (Math.abs(Math.cos(2 * Math.PI * phase)) * r).toFixed(3)
  const outerSweep = waxing ? 1 : 0
  const innerSweep = waxing ? (phase < 0.25 ? 0 : 1) : phase < 0.75 ? 0 : 1
  return `M${c} ${c - r}A${r} ${r} 0 0 ${outerSweep} ${c} ${c + r}A${terminator} ${r} 0 0 ${innerSweep} ${c} ${c - r}Z`
}
