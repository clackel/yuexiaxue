import { describe, expect, it } from 'vitest'
import { markdownExcerpt, markdownHeadings, markdownImages, renderMarkdown } from './markdown'

describe('Markdown rendering', () => {
  it('renders common Markdown while blocking raw HTML', () => {
    const html = renderMarkdown('# 标题\n\n<script>alert(1)</script>\n\n**正文**')

    expect(html).toContain('<h1 id="section-1">标题</h1>')
    expect(html).toContain('<strong>正文</strong>')
    expect(html).not.toContain('<script>')
  })

  it('renders external HTTP images and site uploads only', () => {
    const external = renderMarkdown('![远程图片](https://example.com/image.png)')
    const upload = renderMarkdown('![上传图片](/uploads/0b1c-image.png)')
    const otherRelative = renderMarkdown('![本地图片](/etc/image.png)')
    const traversal = renderMarkdown('![越界](/uploads/../secret.png)')

    expect(external).toContain('https://example.com/image.png')
    expect(external).toContain('loading="lazy"')
    expect(upload).toContain('src="http://localhost:4000/uploads/1200/0b1c-image.png"')
    expect(otherRelative).not.toContain('<img')
    expect(traversal).not.toContain('<img')
  })

  it('目录的 id 与正文标题一致', () => {
    const source = '# 一\n\n正文\n\n## 二 *斜体*'
    const headings = markdownHeadings(source)
    expect(headings.map((item) => item.level)).toEqual([1, 2])
    headings.forEach((item) => expect(renderMarkdown(source)).toContain(`id="${item.id}"`))
  })

  it('大图列表与正文里的编号一致，已知尺寸时提前占位', () => {
    const source = '![甲](/uploads/a.png)\n\n![无效](/etc/b.png)\n\n> ![乙](https://example.com/c.png)'
    const html = renderMarkdown(source, { images: [{ url: '/uploads/a.png', width: 900, height: 600 }] })
    expect(markdownImages(source)).toEqual([
      { url: '/uploads/a.png', alt: '甲' },
      { url: 'https://example.com/c.png', alt: '乙' },
    ])
    expect(html).toContain('width="900" height="600"')
    expect(html).toMatch(/c\.png"[^>]*data-image="1"/)
  })

  it('creates a compact plain-text excerpt', () => {
    expect(markdownExcerpt('## 标题\n\n这是 **正文** 和 [链接](https://example.com)。', 12)).toBe(
      '标题 这是 正文 和 链…'
    )
  })
})
