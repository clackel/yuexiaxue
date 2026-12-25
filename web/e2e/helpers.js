import AxeBuilder from '@axe-core/playwright'
import { expect } from '@playwright/test'
import { deflateSync } from 'node:zlib'

// 只用于一次性的测试库
export const PASSWORD = 'e2e-secret1'
export const ADMIN_STATE = 'e2e-results/admin.json'

let nextIp = 1

/** 直接调用后端接口。每个客户端用不同的 IP，互不占用频率限制 */
export function apiClient(request, token = '') {
  const ip = `198.51.${Math.floor(Math.random() * 250)}.${nextIp++}`
  const call = async (method, path, data, headers = {}) => {
    const response = await request.fetch(`/api${path}`, {
      method,
      data,
      headers: { 'X-Forwarded-For': ip, ...(token && { Authorization: token }), ...headers },
    })
    return { status: response.status(), body: await response.json() }
  }
  const ok = async (...args) => {
    const { status, body } = await call(...args)
    expect(status, JSON.stringify(body)).toBe(200)
    return body.data
  }
  return { call, ok }
}

export async function loginByApi(request, username) {
  const { token, user } = await apiClient(request).ok('POST', '/user/login', { username, password: PASSWORD })
  return { token, user, api: apiClient(request, token) }
}

/** 把登录状态写进页面，省去每个用例都走一遍登录框 */
export async function signIn(page, { token, user }) {
  await page.addInitScript(
    ([savedToken, savedUser]) => {
      if (sessionStorage.getItem('e2e-signed-in')) return
      sessionStorage.setItem('e2e-signed-in', '1')
      localStorage.setItem('token', savedToken)
      localStorage.setItem('user', savedUser)
    },
    [token, JSON.stringify(user)]
  )
}

/** 新建一个用邀请码注册的读者 */
export async function newReader(request, admin, username) {
  const { code } = await admin.api.ok('POST', '/admin/invites', { note: username, days: 1 })
  await apiClient(request).ok('POST', '/user/register', {
    username,
    password: PASSWORD,
    nickname: username,
    inviteCode: code,
  })
  return loginByApi(request, username)
}

/** 没有无障碍问题，也没有横向滚动。先等淡入动画结束，否则会按半透明的颜色算对比度 */
export async function checkPage(page) {
  await page.waitForLoadState('networkidle')
  await page.evaluate(() =>
    Promise.all(
      document
        .getAnimations()
        .filter((item) => item.effect.getComputedTiming().iterations !== Infinity)
        .map((item) => item.finished.catch(() => {}))
    )
  )
  const { violations } = await new AxeBuilder({ page }).analyze()
  expect(violations.map((item) => `${item.id}: ${item.nodes.map((node) => node.target).join(' | ')}`)).toEqual([])
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth
  )
  expect(overflow).toBeLessThanOrEqual(0)
}

export const unique = (prefix) => `${prefix}${Date.now().toString(36)}${Math.floor(Math.random() * 1000)}`

/** 生成一张渐变 PNG，不依赖仓库里的图片 */
export function png(width, height, [r, g, b] = [90, 130, 200]) {
  const rows = Buffer.alloc((width * 3 + 1) * height)
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const at = y * (width * 3 + 1) + 1 + x * 3
      rows[at] = Math.min(255, r + (x * 80) / width)
      rows[at + 1] = Math.min(255, g + (y * 80) / height)
      rows[at + 2] = b
    }
  }
  const header = Buffer.alloc(13)
  header.writeUInt32BE(width, 0)
  header.writeUInt32BE(height, 4)
  header.set([8, 2, 0, 0, 0], 8)
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(rows)),
    chunk('IEND', Buffer.alloc(0)),
  ])
}

function chunk(type, data) {
  const body = Buffer.concat([Buffer.from(type), data])
  const out = Buffer.alloc(data.length + 12)
  out.writeUInt32BE(data.length, 0)
  out.set(body, 4)
  out.writeUInt32BE(crc32(body), data.length + 8)
  return out
}

function crc32(buffer) {
  let crc = ~0
  for (const byte of buffer) {
    crc ^= byte
    for (let bit = 0; bit < 8; bit++) crc = (crc >>> 1) ^ (crc & 1 ? 0xedb88320 : 0)
  }
  return ~crc >>> 0
}

/** 通过接口上传，返回 /uploads/... 地址 */
export async function uploadByApi(request, token, buffer) {
  const response = await request.post('/api/upload', {
    headers: { Authorization: token },
    multipart: { file: { name: 'a.png', mimeType: 'image/png', buffer } },
  })
  return (await response.json()).data.url
}
