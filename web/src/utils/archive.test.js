import { describe, expect, it } from 'vitest'
import { groupByMonth } from './archive'

describe('groupByMonth', () => {
  it('按年月分组并保持顺序', () => {
    const years = groupByMonth([
      { id: 4, createTime: '2027-01-02T08:00:00' },
      { id: 3, createTime: '2026-11-11 09:33:25' },
      { id: 2, createTime: '2026-11-01T08:00:00' },
      { id: 1, createTime: '2026-10-27T08:00:00' },
    ])
    expect(years.map((year) => [year.year, year.count])).toEqual([
      [2027, 1],
      [2026, 3],
    ])
    expect(years[1].months.map((month) => [month.month, month.items.map((item) => item.id)])).toEqual([
      [11, [3, 2]],
      [10, [1]],
    ])
    expect(years[1].months[0].items[0].day).toBe(11)
  })

  it('没有文章时返回空数组', () => {
    expect(groupByMonth(null)).toEqual([])
  })
})
