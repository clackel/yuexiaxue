import { uploadApi } from '../api'
import { errorText } from './request'

export const IMAGE_ACCEPT = 'image/jpeg,image/png,image/gif,image/webp'
const TYPES = IMAGE_ACCEPT.split(',')
// 与后端 UploadStorage.MAX_BYTES 一致
const MAX_BYTES = 5 * 1024 * 1024
const MAX_SIDE = 2560

export const isImage = (file) => TYPES.includes(file.type)

/** 超过大小限制的照片先在浏览器里压小；动图压缩会丢掉动画，直接提示 */
async function shrink(file) {
  if (file.size <= MAX_BYTES) return file
  if (file.type === 'image/gif') throw new Error('动图不能超过 5MB')
  const { convertImage } = await import('../tools/image-convert/convert')
  const { blob } = await convertImage(file, { type: 'auto', quality: 0.86, maxSide: MAX_SIDE })
  if (blob.size > MAX_BYTES) throw new Error('图片太大了，压缩后仍超过 5MB')
  return blob
}

/** 上传一张图片，返回 /uploads/... 地址；失败时抛出带中文说明的 Error */
export async function uploadImage(file, onProgress) {
  if (!isImage(file)) throw new Error('仅支持 JPG、PNG、GIF 或 WebP 图片')
  const image = await shrink(file)
  try {
    return (await uploadApi.image(image, onProgress)).url
  } catch (error) {
    throw new Error(errorText(error), { cause: error })
  }
}

/** Markdown 里的图片说明：取文件名，去掉扩展名和会破坏语法的方括号；截图之类的默认文件名没有意义 */
export function imageAlt(name = '') {
  const text = name.replace(/\.[^.]+$/, '').replace(/[[\]\\]/g, '')
  return /^(image|img|截屏|截图|屏幕截图|screenshot|微信图片|mmexport|dsc|\d)/i.test(text) ? '' : text
}
