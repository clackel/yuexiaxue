import { lunarDate } from '../../utils/lunar'
import { moonIllumination, moonName, moonPhase, principalPhaseOn } from '../../utils/moonPhase'

const isSameDay = (a, b) => a.toDateString() === b.toDateString()

/** 某一天的信息；月相取当地中午 12 点 */
export function describeDay(date, today = new Date()) {
  const noon = new Date(date.getFullYear(), date.getMonth(), date.getDate(), 12)
  const phase = moonPhase(noon)
  const lunar = lunarDate(noon)
  return {
    key: `${noon.getFullYear()}-${noon.getMonth() + 1}-${noon.getDate()}`,
    date: noon,
    day: noon.getDate(),
    phase,
    // 新月到满月之间很难正好落在中午，当天发生的主要月相单独判断
    principal: principalPhaseOn(noon),
    name: moonName(noon),
    lit: Math.round(moonIllumination(phase) * 100),
    lunarText: lunar ? lunar.monthName + lunar.dayName : '',
    // 初一显示月份，其余显示日
    lunarLabel: lunar ? (lunar.day === 1 ? lunar.monthName : lunar.dayName) : '',
    isToday: isSameDay(noon, today),
  }
}

/** 一个月的所有日子，以及月初前的空格数（周一开头） */
export function buildMonth(year, month, today = new Date()) {
  const count = new Date(year, month + 1, 0).getDate()
  return {
    blanks: (new Date(year, month, 1).getDay() + 6) % 7,
    days: Array.from({ length: count }, (_, index) => describeDay(new Date(year, month, index + 1), today)),
  }
}
