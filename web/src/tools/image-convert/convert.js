export const FORMATS = {
  'image/jpeg': { name: 'JPG', extension: 'jpg' },
  'image/webp': { name: 'WebP', extension: 'webp' },
  'image/png': { name: 'PNG', extension: 'png' },
}

/** 等比缩放后的尺寸，只缩小不放大；maxSide 为 0 表示保持原尺寸 */
export function fitSize(width, height, maxSide) {
  const scale = maxSide > 0 ? Math.min(1, maxSide / Math.max(width, height)) : 1
  return { width: Math.max(1, Math.round(width * scale)), height: Math.max(1, Math.round(height * scale)) }
}

export function outputName(name, type) {
  return `${name.replace(/\.[^.]+$/, '') || 'image'}.${FORMATS[type]?.extension || 'png'}`
}

export function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/** 从候选结果里挑最小的；没有改尺寸时，原图也参加比较 */
export function pickSmallest(blobs, original) {
  return [original, ...blobs].filter(Boolean).reduce((best, blob) => (blob.size < best.size ? blob : best))
}

function draw(bitmap, width, height, background) {
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const context = canvas.getContext('2d')
  if (background) {
    context.fillStyle = background
    context.fillRect(0, 0, width, height)
  }
  context.imageSmoothingQuality = 'high'
  context.drawImage(bitmap, 0, 0, width, height)
  return canvas
}

function hasTransparency(bitmap) {
  const { width, height } = fitSize(bitmap.width, bitmap.height, 200)
  const pixels = draw(bitmap, width, height).getContext('2d').getImageData(0, 0, width, height).data
  for (let i = 3; i < pixels.length; i += 4) if (pixels[i] < 250) return true
  return false
}

// 浏览器不支持目标格式时会悄悄换成 PNG，这里当作失败
const encode = (canvas, type, quality) =>
  new Promise((resolve) => canvas.toBlob((blob) => resolve(blob?.type === type ? blob : null), type, quality))

/**
 * 转换一张图片，返回 { blob, width, height, kept }。
 * type 为 'auto' 时把合适的格式都试一遍，取最小的；kept 表示保留了原图，因为转换后不会更小。
 */
export async function convertImage(file, { type, quality, maxSide }) {
  const bitmap = await createImageBitmap(file)
  try {
    const { width, height } = fitSize(bitmap.width, bitmap.height, maxSide)
    const resized = width !== bitmap.width || height !== bitmap.height
    // JPG 没有透明，底色用白色而不是默认的黑色
    const toBlob = (target) => encode(draw(bitmap, width, height, target === 'image/jpeg' && '#fff'), target, quality)
    const original = !resized && (type === 'auto' || type === file.type) ? file : null

    let candidates = [type]
    if (type === 'auto') {
      candidates = ['image/webp']
      if (file.type === 'image/png') candidates.push('image/png')
      if (!hasTransparency(bitmap)) candidates.push('image/jpeg')
    }
    const blobs = []
    for (const target of candidates) blobs.push(await toBlob(target))
    if (!original && !blobs.some(Boolean)) throw new Error('当前浏览器不能导出这种格式')
    const blob = pickSmallest(blobs, original)
    return { blob, width, height, kept: blob === file }
  } finally {
    bitmap.close()
  }
}

export async function supportsWebp() {
  const canvas = document.createElement('canvas')
  canvas.width = canvas.height = 1
  return new Promise((resolve) => canvas.toBlob((blob) => resolve(blob?.type === 'image/webp'), 'image/webp'))
}
