import { expect, test as setup } from '@playwright/test'
import { writeFileSync } from 'node:fs'
import { ADMIN_STATE, apiClient, loginByApi, PASSWORD, png, uploadByApi } from './helpers'

// 准备站长账号和几篇文章；库里已经有数据时直接沿用，可以反复运行
setup('准备数据', async ({ page, request }) => {
  const existing = await apiClient(request).call('POST', '/user/login', { username: 'boss', password: PASSWORD })
  if (existing.status !== 200) {
    // 新装的空库：站长在网页上注册第一个账号，不需要邀请码
    await page.goto('/?login=1')
    await page.getByRole('button', { name: '注册新账号' }).click()
    await page.getByLabel('用户名').fill('boss')
    await page.getByLabel('密码').fill(PASSWORD)
    await page.getByLabel('昵称（选填）').fill('站长')
    await page.getByRole('button', { name: '注册', exact: true }).click()
    await expect(page.getByText('注册成功，现在可以登录了')).toBeVisible()
  }
  const admin = await loginByApi(request, 'boss')
  writeFileSync(ADMIN_STATE, JSON.stringify({ token: admin.token, user: admin.user }))

  const { total } = await admin.api.ok('GET', '/articles/page')
  if (total >= 6) return
  const wide = await uploadByApi(request, admin.token, png(1400, 900))
  const tall = await uploadByApi(request, admin.token, png(700, 1100, [220, 160, 120]))
  const articles = [
    ['很久以前的一篇', '那时候还没有下雪。', ['日记']],
    [
      '没有配图的文章',
      '只有文字。\n\n> 引用一句话\n\n- 第一条\n- 第二条\n\n`代码`和[链接](https://example.com)。',
      ['日记'],
    ],
    [
      '有目录的长文',
      `# 有目录的长文\n\n开头。\n\n## 第一节\n\n${'很长的一段。'.repeat(80)}\n\n## 第二节\n\n内容。\n\n## 第三节\n\n内容。`,
      ['笔记'],
    ],
    ['竖着的画', `画了一张竖图。\n\n![竖图](${tall})`, ['画画']],
    ['两张画', `今天画了两张。\n\n![横图](${wide})\n\n![竖图](${tall})`, ['画画', '日记']],
    ['初雪', `今晚下雪了。\n\n![窗外的雪](${wide})\n\n雪停以后月亮出来了。`, ['日记', '画画']],
  ]
  for (const [title, content, tags] of articles) await admin.api.ok('POST', '/articles', { title, content, tags })
})
