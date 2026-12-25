export const toHex = ([r, g, b]) => `#${[r, g, b].map((v) => Math.round(v).toString(16).padStart(2, '0')).join('')}`

/** 在这个颜色上用深色字还是浅色字 */
export function readableInk([r, g, b]) {
  const linear = [r, g, b].map((v) => (v / 255 <= 0.03928 ? v / 255 / 12.92 : ((v / 255 + 0.055) / 1.055) ** 2.4))
  return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2] > 0.22 ? '#1b2545' : '#ffffff'
}

const distance = (a, b) => (a[0] - b[0]) ** 2 * 2 + (a[1] - b[1]) ** 2 * 4 + (a[2] - b[2]) ** 2 * 3

/**
 * 提取主色：先把相近的颜色归到一格，再从最多的开始挑，跳过和已选颜色太像的。
 * pixels 是 RGBA 数组，返回 [{ rgb, share }]，按占比从大到小。
 */
export function extractPalette(pixels, count = 6) {
  const buckets = new Map()
  let total = 0
  for (let i = 0; i < pixels.length; i += 4) {
    if (pixels[i + 3] < 128) continue
    const key = ((pixels[i] >> 4) << 8) | ((pixels[i + 1] >> 4) << 4) | (pixels[i + 2] >> 4)
    const bucket = buckets.get(key) || { r: 0, g: 0, b: 0, n: 0 }
    bucket.r += pixels[i]
    bucket.g += pixels[i + 1]
    bucket.b += pixels[i + 2]
    bucket.n += 1
    buckets.set(key, bucket)
    total += 1
  }
  if (!total) return []
  const colors = [...buckets.values()]
    .map(({ r, g, b, n }) => ({ rgb: [r / n, g / n, b / n], n }))
    .sort((a, b) => b.n - a.n)

  // 逐步放宽“太像”的标准，颜色少的图也能尽量凑够
  let picked = []
  for (const threshold of [14000, 7000, 3000, 1000]) {
    picked = []
    for (const color of colors) {
      if (picked.every((other) => distance(color.rgb, other.rgb) > threshold)) picked.push({ ...color, n: 0 })
      if (picked.length === count) break
    }
    if (picked.length === count) break
  }
  for (const color of colors) {
    let nearest = picked[0]
    for (const other of picked) if (distance(color.rgb, other.rgb) < distance(color.rgb, nearest.rgb)) nearest = other
    nearest.n += color.n
  }
  return picked.sort((a, b) => b.n - a.n).map(({ rgb, n }) => ({ rgb: rgb.map(Math.round), share: n / total }))
}
