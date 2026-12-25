/** 正文开头如果是和文章标题相同的标题，去掉它，避免重复显示 */
export function withoutTitleHeading(source, title) {
  const text = source || ''
  const match = /^\s*#{1,2}[ \t]+(.+?)[ \t]*#*[ \t]*(?:\r?\n|$)/.exec(text)
  return match && match[1].trim() === (title || '').trim() ? text.slice(match[0].length) : text
}
