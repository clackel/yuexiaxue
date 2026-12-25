import { describe, expect, it } from 'vitest'
import { blockAt, insertLink, prefixLines, uploadPlaceholder, withoutPlaceholders, wrapSelection } from './markdownEdit'

const apply = (value, edit) => value.slice(0, edit.from) + edit.text + value.slice(edit.to)

describe('Markdown editing', () => {
  it('toggles bold around the selection', () => {
    const bold = wrapSelection('今天下雪', 2, 4, '**', '粗体')
    expect(apply('今天下雪', bold)).toBe('今天**下雪**')
    expect(apply('今天**下雪**', wrapSelection('今天**下雪**', 2, 8, '**', '粗体'))).toBe('今天下雪')
    expect(wrapSelection('', 0, 0, '**', '粗体')).toMatchObject({ text: '**粗体**', start: 2, end: 4 })
  })

  it('toggles a prefix on every selected line', () => {
    expect(apply('一\n二\n三', prefixLines('一\n二\n三', 0, 3, '- '))).toBe('- 一\n- 二\n三')
    expect(apply('- 一\n- 二', prefixLines('- 一\n- 二', 1, 6, '- '))).toBe('一\n二')
    expect(apply('一\n', prefixLines('一\n', 2, 2, '> '))).toBe('一\n> ')
  })

  it('selects the part of a link that still needs typing', () => {
    expect(insertLink('看这里', 1, 3)).toMatchObject({ text: '[这里](https://)', start: 6, end: 14 })
    expect(insertLink('https://a.b', 0, 11)).toMatchObject({ text: '[链接文字](https://a.b)', start: 1, end: 5 })
  })

  it('puts pictures in their own paragraph', () => {
    expect(apply('前面后面', blockAt('前面后面', 2, 2, '![](/a.png)'))).toBe('前面\n\n![](/a.png)\n\n后面')
    expect(apply('', blockAt('', 0, 0, '![](/a.png)'))).toBe('![](/a.png)\n\n')
  })

  it('never saves unfinished uploads', () => {
    const text = `前面\n\n${uploadPlaceholder(3)}\n\n后面`
    expect(withoutPlaceholders(text)).toBe('前面\n\n后面')
  })
})
