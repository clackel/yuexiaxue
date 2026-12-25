import { expect, test } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { ADMIN_STATE, apiClient, checkPage, newReader, PASSWORD, png, signIn, unique } from './helpers'

let admin

test.beforeEach(async ({ page, request }) => {
  const saved = JSON.parse(readFileSync(ADMIN_STATE))
  admin = { ...saved, api: apiClient(request, saved.token) }
  await signIn(page, admin)
})

test('用邀请码注册新账号', async ({ page, browser }) => {
  await page.goto('/admin/invites')
  const note = unique('朋友')
  await page.getByLabel(/给谁用/).fill(note)
  await page.getByRole('button', { name: '生成邀请码' }).click()
  const code = await page.getByRole('listitem').filter({ hasText: note }).locator('code').textContent()

  const guest = await browser.newPage({ extraHTTPHeaders: { 'X-Forwarded-For': '192.0.2.77' } })
  await guest.goto('/')
  await guest.getByRole('button', { name: '登录' }).click()
  await guest.getByRole('button', { name: '注册新账号' }).click()
  const username = unique('g')
  await guest.getByLabel('用户名').fill(username)
  await guest.getByLabel('密码', { exact: true }).fill(PASSWORD)
  await guest.getByLabel('邀请码').fill(code.trim())
  await guest.getByRole('button', { name: '注册', exact: true }).click()
  await expect(guest.getByText('注册成功')).toBeVisible()
  await guest.getByLabel('密码', { exact: true }).fill(PASSWORD)
  await guest.getByRole('dialog').getByRole('button', { name: '登录', exact: true }).click()
  await expect(guest.getByRole('button', { name: '我的菜单' })).toBeVisible()
  // 普通账号看不到后台
  await guest.goto('/admin')
  await expect(guest.getByText('这里只有站长能进')).toBeVisible()
  await guest.close()
})

test('新建 AI、给密钥、AI 写草稿、确认发布、撤销密钥', async ({ page, request }) => {
  const username = unique('ai')
  await page.goto('/admin/ai')
  await page.getByText('新建 AI 账号').click()
  await page.getByLabel('昵称').fill(username)
  await page.getByLabel('用户名').fill(username)
  await page.getByRole('button', { name: '新建', exact: true }).click()

  const card = page.getByRole('article').filter({ hasText: username })
  await card.getByRole('button', { name: '新建密钥' }).click()
  await expect(page.getByRole('checkbox', { name: /发布文章/ })).not.toBeChecked()
  await expect(page.getByRole('checkbox', { name: /写草稿/ })).toBeChecked()
  await page.getByLabel('名字').fill('测试程序')
  await page.getByRole('button', { name: '创建', exact: true }).click()
  const secret = await page.getByLabel('密钥已创建').getByRole('textbox').inputValue()
  expect(secret).toMatch(/^yxx_/)
  await page.keyboard.press('Escape')

  const mcp = (name, args) =>
    request.post('/mcp', {
      headers: { Authorization: `Bearer ${secret}`, Accept: 'application/json, text/event-stream' },
      data: { jsonrpc: '2.0', id: 1, method: 'tools/call', params: { name, arguments: args } },
    })
  const title = unique('AI 写的')
  expect((await mcp('create_article', { title, content: '等主人确认' })).status()).toBe(200)

  await page.goto('/my')
  const row = page.getByRole('listitem').filter({ hasText: title })
  await expect(row).toBeVisible()
  await row.getByRole('button', { name: '发布' }).click()
  await page.getByRole('dialog').getByRole('button', { name: '发布' }).click()
  await expect(row).toBeHidden()
  await page.goto('/')
  await expect(page.getByRole('link', { name: title })).toBeVisible()

  await page.goto('/admin/ai')
  await card.getByRole('button', { name: '撤销' }).click()
  await page.getByRole('dialog').getByRole('button', { name: '撤销' }).click()
  await expect(card.getByText('还没有密钥')).toBeVisible()
  expect((await mcp('list_articles', {})).status()).toBe(401)
})

test('重置密码链接只能用一次，停用后不能登录', async ({ page, request, browser }) => {
  const reader = await newReader(request, admin, unique('u'))
  await page.goto('/admin/accounts')
  await page.getByRole('button', { name: `${reader.user.username} 的操作` }).click()
  await page.getByRole('menuitem', { name: '生成重置密码链接' }).click()
  const link = await page.getByLabel('重置密码链接').getByRole('textbox').inputValue()
  await page.keyboard.press('Escape')

  const guest = await browser.newPage({ extraHTTPHeaders: { 'X-Forwarded-For': '192.0.2.78' } })
  await guest.goto(link)
  await guest.getByLabel('新密码').fill('brand-new-1')
  await guest.getByRole('button', { name: '保存新密码' }).click()
  await expect(guest.getByText('新密码已生效')).toBeVisible()
  await guest.close()
  const login = (password) =>
    apiClient(request).call('POST', '/user/login', { username: reader.user.username, password })
  expect((await login('brand-new-1')).status).toBe(200)

  await page.getByRole('button', { name: `${reader.user.username} 的操作` }).click()
  await page.getByRole('menuitem', { name: '停用账号' }).click()
  await page.getByRole('dialog').getByRole('button', { name: '停用' }).click()
  await expect(page.getByText('已停用').first()).toBeVisible()
  expect((await login('brand-new-1')).status).toBe(403)
})

test('换首页封面和介绍', async ({ page }) => {
  await page.goto('/admin/look')
  await page.getByLabel('首页一句话介绍').fill('测试用的介绍')
  await page
    .locator('input[type=file]')
    .first()
    .setInputFiles({ name: 'c.png', mimeType: 'image/png', buffer: png(1600, 800) })
  await expect(page.getByRole('img', { name: '首页封面（白天）', exact: true })).toBeVisible()
  await page.getByRole('button', { name: '保存外观' }).click()
  await expect(page.getByText('外观已更新')).toBeVisible()

  await page.goto('/')
  await expect(page.getByText('测试用的介绍')).toBeVisible()
  await expect(page.locator('.cover img')).toHaveAttribute('src', /\/uploads\//)
  await admin.api.ok('PUT', '/admin/site', { snow: true })
})

for (const section of ['look', 'ai', 'accounts', 'invites', 'log']) {
  test(`后台页面检查 ${section}`, async ({ page }) => {
    await page.goto(`/admin/${section}`)
    await checkPage(page)
  })
}
