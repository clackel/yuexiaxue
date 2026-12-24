import { describe, expect, it } from 'vitest'
import { resolveCountdown } from './countdown/dates'
import { formatClock, nextMode } from './focus-timer/timer'
import { fitSize, formatBytes, outputName, pickSmallest } from './image-convert/convert'
import { buildMonth } from './moon-calendar/month'
import { extractPalette, readableInk, toHex } from './palette/extract'
import { findTool, tools } from './registry'
import { addTap, tempoFrom } from './tap-tempo/tempo'

describe('清单', () => {
  it('名字不重复，都能找到并加载', async () => {
    expect(new Set(tools.map((tool) => tool.name)).size).toBe(tools.length)
    expect(findTool('没有这个')).toBeNull()
    for (const tool of tools) expect((await tool.component()).default).toBeTruthy()
  })
})

describe('图片压缩', () => {
  it('等比缩小，不放大', () => {
    expect(fitSize(4000, 3000, 2000)).toEqual({ width: 2000, height: 1500 })
    expect(fitSize(900, 2480, 1240)).toEqual({ width: 450, height: 1240 })
    expect(fitSize(300, 200, 1920)).toEqual({ width: 300, height: 200 })
    expect(fitSize(300, 200, 0)).toEqual({ width: 300, height: 200 })
  })

  it('挑最小的结果，原图更小时保留原图', () => {
    const [small, big, original] = [{ size: 40 }, { size: 80 }, { size: 60 }]
    expect(pickSmallest([big, small, null], original)).toBe(small)
    expect(pickSmallest([big], original)).toBe(original)
    // 改了尺寸时没有原图可选
    expect(pickSmallest([big, null], null)).toBe(big)
  })

  it('文件名和大小', () => {
    expect(outputName('我的.照片.png', 'image/jpeg')).toBe('我的.照片.jpg')
    expect([500, 20480, 1572864].map(formatBytes)).toEqual(['500 B', '20 KB', '1.5 MB'])
  })
})

describe('图片取色', () => {
  it('按占比给出主色，忽略透明像素', () => {
    const pixels = [
      ...Array(6).fill([255, 0, 0, 255]).flat(),
      ...Array(3).fill([0, 0, 255, 255]).flat(),
      ...Array(9).fill([0, 255, 0, 0]).flat(),
    ]
    const palette = extractPalette(pixels, 6)
    expect(palette.map((color) => toHex(color.rgb))).toEqual(['#ff0000', '#0000ff'])
    expect(palette[0].share).toBeCloseTo(2 / 3)
  })

  it('全透明的图没有颜色', () => {
    expect(extractPalette([0, 0, 0, 0])).toEqual([])
  })

  it('深色配白字，浅色配深字', () => {
    expect(readableInk([10, 20, 60])).toBe('#ffffff')
    expect(readableInk([240, 240, 220])).toBe('#1b2545')
    expect(readableInk([120, 118, 137])).toBe('#ffffff')
  })
})

describe('月相日历', () => {
  it('一个月里各有一次新月和满月左右', () => {
    const { blanks, days } = buildMonth(2026, 11, new Date(2026, 11, 25))
    expect(blanks).toBe(1)
    expect(days).toHaveLength(31)
    expect(days.filter((day) => day.principal).map((day) => [day.day, day.principal])).toEqual([
      [1, '下弦月'],
      [9, '新月'],
      [17, '上弦月'],
      [24, '满月'],
      [31, '下弦月'],
    ])
    expect(days.find((day) => day.isToday).day).toBe(25)
  })
})

describe('专注计时', () => {
  it('时间格式和轮次', () => {
    expect([1500000, 59001, 0, -5].map(formatClock)).toEqual(['25:00', '01:00', '00:00', '00:00'])
    expect([nextMode('focus', 1), nextMode('focus', 4), nextMode('short', 1)]).toEqual(['short', 'long', 'focus'])
  })
})

describe('倒数日', () => {
  const today = new Date(2026, 11, 25, 23, 30)
  const resolve = (date, repeat) => resolveCountdown({ date, repeat }, today)

  it('一次性的日子', () => {
    expect(resolve('2026-12-31', 'none').days).toBe(6)
    expect(resolve('2026-12-25', 'none').days).toBe(0)
    expect(resolve('2026-12-20', 'none').days).toBe(-5)
  })

  it('每年公历', () => {
    expect(resolve('2000-01-01', 'solar').days).toBe(7)
    expect(resolve('2000-12-25', 'solar').days).toBe(0)
    // 2027 年没有 2 月 29 日
    expect(resolve('2024-02-29', 'solar').date.toDateString()).toBe(new Date(2027, 1, 28).toDateString())
  })

  it('大月三十出生的人，小月按廿九过', () => {
    // 2024 年 2 月 9 日是腊月三十，2027 年的腊月只有廿九
    expect(resolve('2024-02-09', 'lunar').date.toDateString()).toBe(new Date(2027, 1, 5).toDateString())
  })

  it('每年农历：2027 年春节是 2 月 6 日，除夕是前一天', () => {
    expect(resolve('2026-02-17', 'lunar').date.toDateString()).toBe(new Date(2027, 1, 6).toDateString())
    expect(resolve('2025-01-28', 'lunar').date.toDateString()).toBe(new Date(2027, 1, 5).toDateString())
  })
})

describe('节拍测速', () => {
  it('算出稳定的速度，个别点歪影响不大', () => {
    const steady = Array.from({ length: 12 }, (_, index) => index * 500)
    expect(tempoFrom(steady)).toBeCloseTo(120)
    const shaky = steady.map((time, index) => time + (index === 11 ? 60 : 0))
    expect(Math.abs(tempoFrom(shaky) - 120)).toBeLessThan(2)
    expect(tempoFrom([0, 500])).toBeNull()
  })

  it('停顿太久重新开始', () => {
    expect(addTap([0, 500, 1000], 5000)).toEqual([5000])
    expect(addTap([0, 500], 1000)).toEqual([0, 500, 1000])
  })
})
