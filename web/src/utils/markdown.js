import DOMPurify from 'dompurify'
import MarkdownIt from 'markdown-it'
import { thumbUrl } from './media'

const markdown = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  typographer: true,
})

const defaultLinkOpen = markdown.renderer.rules.link_open
markdown.renderer.rules.link_open = (tokens, index, options, env, self) => {
  const token = tokens[index]
  token.attrSet('target', '_blank')
  token.attrSet('rel', 'noopener noreferrer')
  return defaultLinkOpen ? defaultLinkOpen(tokens, index, options, env, self) : self.renderToken(tokens, index, options)
}

// 只渲染外部 http(s) 图片和本站上传的图片（/uploads/...，补全为后端地址）
const UPLOAD_PATH = /^\/uploads\/[\w.-]+$/

const defaultImage = markdown.renderer.rules.image
markdown.renderer.rules.image = (tokens, index, options, env, self) => {
  const token = tokens[index]
  const src = token.attrGet('src') || ''
  if (UPLOAD_PATH.test(src)) {
    token.attrSet('src', thumbUrl(src, 1200))
  } else if (!/^https?:\/\//i.test(src)) {
    return ''
  }
  // 已知尺寸时写上宽高，图片加载前就占好位置，正文不会跳动
  const size = env.sizes?.get(src)
  if (size?.width && size?.height) {
    token.attrSet('width', String(size.width))
    token.attrSet('height', String(size.height))
  }
  token.attrSet('loading', 'lazy')
  // 按出现顺序编号，点击时据此打开对应的大图（见 MarkdownContent.vue）
  env.imageCount = (env.imageCount ?? -1) + 1
  token.attrSet('data-image', String(env.imageCount))
  token.attrSet('role', 'button')
  token.attrSet('tabindex', '0')
  return defaultImage ? defaultImage(tokens, index, options, env, self) : self.renderToken(tokens, index, options)
}

// 给标题加上 id，供目录跳转
markdown.core.ruler.push('heading_ids', (state) => {
  let count = 0
  state.tokens.forEach((token) => {
    if (token.type === 'heading_open') token.attrSet('id', `section-${++count}`)
  })
})

/** images: [{ url, width, height }]，由后端给出的图片尺寸 */
export function renderMarkdown(source, { images = [] } = {}) {
  const env = { sizes: new Map(images.map((image) => [image.url, image])) }
  const rendered = markdown.render(source || '', env)
  return DOMPurify.sanitize(rendered, {
    USE_PROFILES: { html: true },
    ADD_ATTR: ['target', 'rel', 'loading'],
  })
}

/** 目录：[{ id, level, text }]，id 与 renderMarkdown 生成的一致 */
export function markdownHeadings(source) {
  const tokens = markdown.parse(source || '', {})
  return tokens.flatMap((token, index) =>
    token.type === 'heading_open'
      ? [{ id: token.attrGet('id'), level: Number(token.tag.slice(1)), text: tokens[index + 1].content }]
      : []
  )
}

/** 正文里能显示的图片，顺序与渲染结果中的 data-image 一致 */
export function markdownImages(source) {
  const images = []
  const visit = (tokens) => {
    for (const token of tokens) {
      const url = token.type === 'image' ? token.attrGet('src') || '' : ''
      if (UPLOAD_PATH.test(url) || /^https?:\/\//i.test(url)) images.push({ url, alt: token.content })
      if (token.children) visit(token.children)
    }
  }
  visit(markdown.parse(source || '', {}))
  return images
}

export function markdownExcerpt(source, maxLength = 180) {
  const plain = (source || '')
    .replace(/!\[[^\]]*]\([^)]*\)/g, '')
    .replace(/\[([^\]]+)]\([^)]*\)/g, '$1')
    .replace(/[`#>*_~-]+/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
  if (plain.length <= maxLength) return plain
  return `${plain.slice(0, maxLength).trim()}…`
}
