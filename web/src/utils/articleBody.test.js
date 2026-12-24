import { describe, expect, it } from 'vitest'
import { withoutTitleHeading } from './articleBody'

describe('withoutTitleHeading', () => {
  it('只去掉与标题相同的开头标题', () => {
    expect(withoutTitleHeading('# 月亮\n\n正文', '月亮').trim()).toBe('正文')
    expect(withoutTitleHeading('# Dust of Snow\n\n正文', 'Hello')).toBe('# Dust of Snow\n\n正文')
    expect(withoutTitleHeading('正文\n\n# 月亮', '月亮')).toBe('正文\n\n# 月亮')
    expect(withoutTitleHeading(undefined, '月亮')).toBe('')
  })
})
