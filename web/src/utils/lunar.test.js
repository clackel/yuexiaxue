import { describe, expect, it } from 'vitest'
import { lunarDate, lunarDayName, lunarText } from './lunar'

describe('农历', () => {
  it('日期写法', () => {
    expect([1, 10, 11, 19, 20, 21, 29, 30].map(lunarDayName)).toEqual([
      '初一',
      '初十',
      '十一',
      '十九',
      '二十',
      '廿一',
      '廿九',
      '三十',
    ])
  })

  it.each([
    [2012, 8, 17, '七月初一'],
    [2018, 11, 7, '九月三十'],
    [2023, 4, 19, '闰二月廿九'],
    [2027, 2, 5, '腊月廿九'],
    [2027, 2, 6, '正月初一'],
    [2030, 2, 2, '腊月三十'],
    [2030, 2, 3, '正月初一'],
  ])('%i 年 %i 月 %i 日是%s（浏览器自带的农历在部分日期会算错）', (year, month, day, expected) => {
    expect(lunarText(new Date(year, month - 1, day))).toBe(expected)
  })

  it('超出范围时不给出错误答案', () => {
    expect(lunarDate(new Date(1900, 0, 1))).toBeNull()
    expect(lunarText(new Date(2060, 0, 1))).toBe('')
  })

  it('春节和中秋对得上', () => {
    expect(lunarText(new Date(2026, 1, 17, 12))).toBe('正月初一')
    expect(lunarText(new Date(2026, 8, 25, 12))).toBe('八月十五')
    expect(lunarDate(new Date(2026, 11, 25, 12)).day).toBe(17)
  })
})
