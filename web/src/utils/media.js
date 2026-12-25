const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:4000'

export function mediaUrl(url) {
  if (!url) return ''
  if (/^(https?:)?\/\//i.test(url) || url.startsWith('data:') || url.startsWith('blob:')) {
    return url
  }
  if (url.startsWith('/')) {
    return `${API_BASE_URL}${url}`
  }
  return url
}

const UPLOAD_FILE = /^\/uploads\/([\w-]+\.\w+)$/

/** 上传图片的小图地址，width 只支持 480 和 1200；没有小图时后端会返回原图 */
export function thumbUrl(url, width = 480) {
  const match = UPLOAD_FILE.exec(url || '')
  return mediaUrl(match ? `/uploads/${width}/${match[1]}` : url)
}

export function normalizeUserMedia(user) {
  if (!user) return user
  return {
    ...user,
    avatar: mediaUrl(user.avatar),
  }
}
