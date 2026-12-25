import { describe, expect, it } from 'vitest'
import { imageAlt, uploadImage } from './upload'

describe('Image upload helpers', () => {
  it('uses meaningful file names as the description', () => {
    expect(imageAlt('窗边的[小鱼].png')).toBe('窗边的小鱼')
    expect(imageAlt('IMG_2031.jpeg')).toBe('')
    expect(imageAlt('image.png')).toBe('')
    expect(imageAlt('20261225.png')).toBe('')
  })

  it('rejects files that are not pictures before uploading', async () => {
    await expect(uploadImage(new File(['x'], 'a.svg', { type: 'image/svg+xml' }))).rejects.toThrow('仅支持')
  })
})
