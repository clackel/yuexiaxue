import { lunarDate } from '../../utils/lunar'

const DAY_MS = 86400000
const dayNumber = (date) => Math.round(Date.UTC(date.getFullYear(), date.getMonth(), date.getDate()) / DAY_MS)
const parse = (text) => {
  const [year, month, day] = text.split('-').map(Number)
  return new Date(year, month - 1, day, 12)
}

export const daysBetween = (from, to) => dayNumber(to) - dayNumber(from)

/** 某年的“几月几日”，2 月 29 日在平年按 2 月 28 日算 */
function anniversaryIn(year, origin) {
  const date = new Date(year, origin.getMonth(), origin.getDate(), 12)
  return date.getMonth() === origin.getMonth() ? date : new Date(year, origin.getMonth() + 1, 0, 12)
}

/** 从 today 起第一个与 origin 农历月日相同的日子；闰月按平月算，没有三十的小月按廿九算 */
function nextLunar(origin, today) {
  const target = lunarDate(origin)
  if (!target) return null
  for (let offset = 0; offset <= 390; offset += 1) {
    const date = new Date(today.getFullYear(), today.getMonth(), today.getDate() + offset, 12)
    const lunar = lunarDate(date)
    if (!lunar) return null
    if (lunar.month === target.month && !lunar.leap && lunar.day === Math.min(target.day, lunar.length)) return date
  }
  return null
}

/**
 * 计算一个日子还有多少天。
 * item: { date: '2026-02-17', repeat: 'none' | 'solar' | 'lunar' }
 * 返回 { date: 目标日期, days: 天数 }，days 为负表示已经过去。
 */
export function resolveCountdown(item, today = new Date()) {
  const origin = parse(item.date)
  let date = origin
  if (item.repeat === 'solar') {
    date = anniversaryIn(today.getFullYear(), origin)
    if (daysBetween(today, date) < 0) date = anniversaryIn(today.getFullYear() + 1, origin)
  } else if (item.repeat === 'lunar') {
    date = nextLunar(origin, today) || origin
  }
  return { date, days: daysBetween(today, date) }
}
