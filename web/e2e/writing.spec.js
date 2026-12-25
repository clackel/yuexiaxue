import { expect, test } from '@playwright/test'
import { readFileSync } from 'node:fs'
import { ADMIN_STATE, apiClient, checkPage, loginByApi, newReader, PASSWORD, png, signIn, unique } from './helpers'

const adminOf = (request) => {
  const saved = JSON.parse(readFileSync(ADMIN_STATE))
  return { ...saved, api: apiClient(request, saved.token) }
}
const body = (page) => page.getByRole('textbox', { name: '正文，使用 Markdown' })

test('用登录框登录，写草稿，刷新后接着写，传图后发布', async ({ page, request }) => {
  const reader = await newReader(request, adminOf(request), unique('w'))
  await page.goto('/editor')
  await page.getByLabel('用户名').fill(reader.user.username)
  await page.getByLabel('密码', { exact: true }).fill(PASSWORD)
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(/\/editor$/)

  const title = unique('雪夜')
  await page.getByRole('textbox', { name: '标题' }).fill(title)
  await body(page).fill('第一段。\n\n')
  await expect(page.getByText('已存在这台设备上')).toBeVisible()
  await expect(page.getByText('草稿已保存')).toBeVisible({ timeout: 10_000 })
  await expect(page).toHaveURL(/\/editor\/\d+$/)
  await checkPage(page)

  await page.reload()
  await expect(body(page)).toHaveValue('第一段。')

  await body(page).press('ControlOrMeta+End')
  await page.locator('input[type=file][multiple]').setInputFiles([
    { name: '窗外.png', mimeType: 'image/png', buffer: png(900, 600) },
    { name: 'IMG_01.png', mimeType: 'image/png', buffer: png(500, 700, [200, 120, 90]) },
  ])
  await expect(body(page)).toHaveValue(/!\[窗外\]\(\/uploads\/[\w-]+\.png\)\s+!\[\]\(\/uploads\/[\w-]+\.png\)/)

  await page.getByLabel('添加标签').fill('日记')
  await page.keyboard.press('Enter')
  await page.getByRole('button', { name: '发布', exact: true }).click()
  await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible()
  await expect(page.getByRole('button', { name: /窗外/ })).toBeVisible()

  await page.goto('/')
  await expect(page.getByRole('link', { name: title })).toBeVisible()
})

test('已发布的文章不会自动改动，没保存的内容能恢复', async ({ page, request }) => {
  const reader = await newReader(request, adminOf(request), unique('p'))
  const { id } = await reader.api.ok('POST', '/articles', { title: '公开的文章', content: '原文' })
  await signIn(page, reader)

  await page.goto(`/editor/${id}`)
  await body(page).fill('改到一半')
  await page.getByRole('link', { name: '月下雪首页' }).click()
  await expect(page.getByText('下次打开会恢复')).toBeVisible()
  expect((await reader.api.ok('GET', `/articles/${id}`)).content).toBe('原文')

  await page.goto(`/editor/${id}`)
  await expect(page.getByText(/已恢复/)).toBeVisible()
  await expect(body(page)).toHaveValue('改到一半')
  await page.getByRole('button', { name: '保存修改' }).click()
  await expect(page.getByText('改到一半')).toBeVisible()
})

test('在别处改过时先问再覆盖', async ({ page, request }) => {
  const reader = await newReader(request, adminOf(request), unique('c'))
  const { id } = await reader.api.ok('POST', '/articles', { title: '草稿', content: '原文', status: 'draft' })
  await signIn(page, reader)
  await page.goto(`/editor/${id}`)
  await expect(body(page)).toHaveValue('原文')

  await page.waitForTimeout(1100)
  await reader.api.ok('PUT', `/articles/${id}`, { title: '草稿', content: '手机上写的', status: 'draft' })
  await body(page).fill('电脑上写的')
  await page.getByRole('button', { name: '存草稿' }).click()
  await expect(page.getByRole('alert')).toContainText('别处被改过')
  expect((await reader.api.ok('GET', `/articles/${id}`)).content).toBe('手机上写的')

  await page.getByRole('button', { name: '用我这份覆盖' }).click()
  await expect(page.getByText('草稿已保存')).toBeVisible()
  expect((await reader.api.ok('GET', `/articles/${id}`)).content).toBe('电脑上写的')
})

test('评论、回复、喜欢、收藏、关注和通知', async ({ page, request }) => {
  const admin = adminOf(request)
  const author = await newReader(request, admin, unique('a'))
  const reader = await newReader(request, admin, unique('r'))
  const { id } = await author.api.ok('POST', '/articles', { title: unique('互动'), content: '正文' })
  await signIn(page, reader)

  await page.goto(`/articles/${id}`)
  await page.getByRole('button', { name: /^喜欢/ }).first().click()
  await page.getByRole('button', { name: '收藏' }).click()
  await page.getByRole('combobox', { name: '评论内容' }).fill('写得真好')
  await page.getByRole('button', { name: '发送' }).click()
  await expect(page.getByText('写得真好')).toBeVisible()
  await page.goto('/bookmarks')
  await expect(page.locator(`a[href="/articles/${id}"]`)).toBeVisible()
  await checkPage(page)
  await page.goto(`/users/${author.user.id}`)
  await page.getByRole('button', { name: '关注' }).click()
  await expect(page.getByRole('button', { name: '已关注' })).toBeVisible()
  await page.goto('/following')
  await expect(page.locator(`a[href="/articles/${id}"]`)).toBeVisible()
  await checkPage(page)

  const latest = await loginByApi(request, author.user.username)
  expect((await latest.api.ok('GET', '/notifications/unread-count')).count).toBe(3)
})

for (const path of ['/my', '/settings', '/notifications', '/bookmarks', '/following', '/editor']) {
  test(`个人页面检查 ${path}`, async ({ page, request }) => {
    await signIn(page, adminOf(request))
    await page.goto(path)
    await expect(page.getByRole('heading', { level: 1 })).toHaveCount(1)
    await checkPage(page)
  })
}
