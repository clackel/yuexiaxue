import { expect, test } from '@playwright/test'
import { checkPage } from './helpers'

const isPhone = (testInfo) => testInfo.project.name.startsWith('phone')

test.beforeEach(({ page }) => {
  page.on('pageerror', (error) => {
    throw error
  })
})

test('从首页读到文章、看大图、去下一篇', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('link', { name: '两张画' }).first().click()
  await expect(page.getByRole('heading', { level: 1, name: '两张画' })).toBeVisible()
  await expect(page).toHaveTitle('两张画 - 月下雪')

  await page.getByRole('button', { name: /横图/ }).click()
  const viewer = page.getByRole('dialog')
  await expect(viewer.getByRole('img')).toBeVisible()
  await page.keyboard.press('ArrowRight')
  await page.keyboard.press('Escape')
  await expect(viewer).toBeHidden()

  await page.getByRole('navigation', { name: '上一篇和下一篇' }).getByRole('link').first().click()
  await expect(page.getByRole('heading', { level: 1, name: '两张画' })).toBeHidden()
})

test('搜索、画廊和归档都能找到文章', async ({ page }) => {
  await page.goto('/search')
  await page.getByRole('searchbox').fill('月亮')
  await page.keyboard.press('Enter')
  await expect(page.getByRole('link', { name: '初雪' })).toBeVisible()

  // 改版前的搜索地址
  await page.goto('/community?q=月亮')
  await expect(page.getByText('找到 1 篇')).toBeVisible()

  await page.goto('/gallery')
  await expect(page.getByRole('button', { name: '查看大图：窗外的雪' })).toBeVisible()
  await page.goto('/archive')
  await page.getByRole('link', { name: '很久以前的一篇' }).click()
  await expect(page.getByText('那时候还没有下雪。')).toBeVisible()
})

test('跟随系统外观，也能手动切换并记住', async ({ page }, testInfo) => {
  const dark = testInfo.project.name.endsWith('dark')
  await page.goto('/')
  await expect(page.locator('html')).toHaveAttribute('data-theme', dark ? 'dark' : 'light')

  await page.getByRole('button', { name: isPhone(testInfo) ? '菜单' : '外观' }).click()
  await page.getByRole('menuitemradio', { name: dark ? '白天' : '夜里' }).click()
  await page.reload()
  await expect(page.locator('html')).toHaveAttribute('data-theme', dark ? 'light' : 'dark')
})

test('不存在的文章返回 404 并给出回首页的路', async ({ page }) => {
  const response = await page.goto('/articles/999999')
  expect(response.status()).toBe(404)
  await expect(page.getByText('没有找到这篇文章')).toBeVisible()
})

test('没登录时打开个人页面会先登录', async ({ page }) => {
  await page.goto('/settings')
  await expect(page.getByRole('dialog', { name: '登录' })).toBeVisible()
  await expect(page.getByLabel('用户名')).toBeFocused()
  await checkPage(page)
})

for (const path of ['/', '/gallery', '/archive', '/search?q=雪', '/tools', '/users/1', '/no-such-page']) {
  test(`页面检查 ${path}`, async ({ page }) => {
    await page.goto(path)
    await checkPage(page)
  })
}

test('页面检查 文章', async ({ page }) => {
  for (const title of ['初雪', '有目录的长文', '没有配图的文章']) {
    await page.goto('/archive')
    await page.getByRole('link', { name: title }).click()
    await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible()
    await checkPage(page)
  }
})

test('页面检查 小工具', async ({ page }) => {
  await page.goto('/tools')
  const links = await page
    .getByRole('main')
    .getByRole('link')
    .evaluateAll((items) => items.map((item) => item.href))
  expect(links.length).toBeGreaterThanOrEqual(6)
  for (const href of links) {
    await page.goto(href)
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await checkPage(page)
  }
})
