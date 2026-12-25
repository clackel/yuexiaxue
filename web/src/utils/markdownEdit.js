// 编辑器里对文本的处理。每个函数接收当前文本和选区，返回 { text, start, end }，
// 表示用 text 替换原来的 [from, to)，然后选中 [start, end)。

/** 给选中的文字两边加标记；已经有标记时去掉 */
export function wrapSelection(value, from, to, mark, placeholder) {
  const selected = value.slice(from, to)
  if (selected.length >= mark.length * 2 && selected.startsWith(mark) && selected.endsWith(mark)) {
    const text = selected.slice(mark.length, -mark.length)
    return { from, to, text, start: from, end: from + text.length }
  }
  const inner = selected || placeholder
  return { from, to, text: mark + inner + mark, start: from + mark.length, end: from + mark.length + inner.length }
}

/** 给选中的每一行加前缀（标题、引用、列表）；全都有前缀时去掉 */
export function prefixLines(value, from, to, prefix) {
  const lineStart = value.lastIndexOf('\n', from - 1) + 1
  const nextBreak = value.indexOf('\n', Math.max(to, lineStart))
  const lineEnd = nextBreak < 0 ? value.length : nextBreak
  const lines = value.slice(lineStart, lineEnd).split('\n')
  const remove = lines.every((line) => line.startsWith(prefix))
  const text = lines.map((line) => (remove ? line.slice(prefix.length) : prefix + line)).join('\n')
  return { from: lineStart, to: lineEnd, text, start: lineStart + text.length, end: lineStart + text.length }
}

export function insertLink(value, from, to) {
  const selected = value.slice(from, to)
  if (/^https?:\/\/\S+$/.test(selected)) {
    return { from, to, text: `[链接文字](${selected})`, start: from + 1, end: from + 5 }
  }
  const label = selected || '链接文字'
  const start = from + label.length + 3
  return { from, to, text: `[${label}](https://)`, start, end: start + 8 }
}

/** 图片单独成段：前后各留一个空行 */
export function blockAt(value, from, to, block) {
  const before = value.slice(0, from)
  const after = value.slice(to)
  const lead = !before || before.endsWith('\n\n') ? '' : before.endsWith('\n') ? '\n' : '\n\n'
  const tail = after.startsWith('\n\n') ? '' : after.startsWith('\n') ? '\n' : '\n\n'
  const text = lead + block + tail
  return { from, to, text, start: from + text.length, end: from + text.length }
}

const PLACEHOLDER = /!\[正在上传 \d+\]\(\)\n{0,2}/g

export const uploadPlaceholder = (number) => `![正在上传 ${number}]()`

/** 保存时去掉还没传完的图片占位 */
export const withoutPlaceholders = (text) => text.replace(PLACEHOLDER, '')
