// 公历转农历。不用浏览器自带的农历（Intl），因为它在新月接近午夜时会错一天，
// 例如把 2027 年春节算成 2 月 7 日（应为 2 月 6 日）。
// 下表 1901–2049 年已与天文新月逐月核对（1929 年以前历法用北京地方时，与东八区差十几分钟）。每年一个十六进制数：
// 末位是闰几月（0 为没有），中间 12 个二进制位依次是一到十二月的大小月，最高位是闰月的大小月。
const YEARS = `
  04ae0 0a570 054d5 0d260 0d950 16554 056a0 09ad0 055d2 04ae0
  0a5b6 0a4d0 0d250 1d255 0b540 0d6a0 0ada2 095b0 14977 04970
  0a4b0 0b4b5 06a50 06d40 1ab54 02b60 09570 052f2 04970 06566
  0d4a0 0ea50 16a95 05ad0 02b60 186e3 092e0 1c8d7 0c950 0d4a0
  1d8a6 0b550 056a0 1a5b4 025d0 092d0 0d2b2 0a950 0b557 06ca0
  0b550 15355 04da0 0a5b0 14573 052b0 0a9a8 0e950 06aa0 0aea6
  0ab50 04b60 0aae4 0a570 05260 0f263 0d950 05b57 056a0 096d0
  04dd5 04ad0 0a4d0 0d4d4 0d250 0d558 0b540 0b6a0 195a6 095b0
  049b0 0a974 0a4b0 0b27a 06a50 06d40 0af46 0ab60 09570 04af5
  04970 064b0 074a3 0ea50 06b58 05ac0 0ab60 096d5 092e0 0c960
  0d954 0d4a0 0da50 07552 056a0 0abb7 025d0 092d0 0cab5 0a950
  0b4a0 0baa4 0ad50 055d9 04ba0 0a5b0 15176 052b0 0a930 07954
  06aa0 0ad50 05b52 04b60 0a6e6 0a4e0 0d260 0ea65 0d530 05aa0
  076a3 096d0 04afb 04ad0 0a4d0 1d0b6 0d250 0d520 0dd45 0b5a0
  056d0 055b2 049b0 0a577 0a4b0 0aa50 1b255 06d20 0ada0
`
  .trim()
  .split(/\s+/)
  .map((code) => Number.parseInt(code, 16))

const FIRST_YEAR = 1901
const DAY_MS = 86400000
const START = Date.UTC(1901, 1, 19)
const MONTHS = ['正月', '二月', '三月', '四月', '五月', '六月', '七月', '八月', '九月', '十月', '十一月', '腊月']
const DIGITS = '一二三四五六七八九十'

/** 所有农历月，按时间排列：[{ start: 从 1901 年春节起的天数, year, month, leap, length }] */
const months = []
let total = 0
YEARS.forEach((code, index) => {
  for (let month = 1; month <= 12; month += 1) {
    const add = (leap, isLong) => {
      const length = isLong ? 30 : 29
      months.push({ start: total, year: FIRST_YEAR + index, month, leap, length })
      total += length
    }
    add(false, code & (0x10000 >> month))
    if ((code & 0xf) === month) add(true, code & 0x10000)
  }
})

export function lunarDayName(day) {
  if (day === 20) return '二十'
  if (day === 30) return '三十'
  if (day <= 10) return `初${DIGITS[day - 1]}`
  return `${day < 20 ? '十' : '廿'}${DIGITS[(day % 10) - 1]}`
}

/**
 * 某天（本地时间）的农历：{ year, month, leap, day, length, monthName, dayName }，length 是这个月的天数。
 * 超出 1901–2049 年的范围时返回 null。
 */
export function lunarDate(date = new Date()) {
  const offset = Math.round((Date.UTC(date.getFullYear(), date.getMonth(), date.getDate()) - START) / DAY_MS)
  if (offset < 0 || offset >= total) return null
  let low = 0
  let high = months.length - 1
  while (low < high) {
    const middle = Math.ceil((low + high) / 2)
    if (months[middle].start <= offset) low = middle
    else high = middle - 1
  }
  const { start, ...info } = months[low]
  const day = offset - start + 1
  return { ...info, day, monthName: `${info.leap ? '闰' : ''}${MONTHS[info.month - 1]}`, dayName: lunarDayName(day) }
}

export function lunarText(date = new Date()) {
  const lunar = lunarDate(date)
  return lunar ? `${lunar.monthName}${lunar.dayName}` : ''
}
