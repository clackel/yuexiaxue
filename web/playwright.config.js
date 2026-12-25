import { defineConfig, devices } from '@playwright/test'

// 用正式构建的页面 + 真实后端 + 真实 MySQL 测试，地址结构与线上一致（/api 转发给后端）。
// 需要先运行 npm run build 和 server 目录下的 mvn package，并准备一个专用的空库（见 docs/DEVELOPMENT.md）。
const WEB_PORT = 3100
const API_PORT = 4100
const baseURL = `http://127.0.0.1:${WEB_PORT}`
const { E2E_DB_URL, E2E_DB_USERNAME = 'root', E2E_DB_PASSWORD = '' } = process.env

const desktop = { ...devices['Desktop Chrome'], viewport: { width: 1280, height: 800 } }
const phone = devices['Pixel 7']
const reading = /reading\.spec\.js/

export default defineConfig({
  testDir: 'e2e',
  outputDir: 'e2e-results',
  fullyParallel: true,
  forbidOnly: Boolean(process.env.CI),
  retries: process.env.CI ? 1 : 0,
  workers: process.env.CI ? 4 : 6,
  timeout: 30_000,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never', outputFolder: 'e2e-report' }]] : 'list',
  use: {
    baseURL,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'setup', testMatch: /setup\.js/ },
    { name: 'desktop-light', use: { ...desktop, colorScheme: 'light' }, dependencies: ['setup'] },
    { name: 'desktop-dark', use: { ...desktop, colorScheme: 'dark' }, testMatch: reading, dependencies: ['setup'] },
    { name: 'phone-light', use: { ...phone, colorScheme: 'light' }, testMatch: reading, dependencies: ['setup'] },
    {
      name: 'phone-dark',
      use: { ...phone, colorScheme: 'dark' },
      testMatch: /(reading|writing)\.spec\.js/,
      dependencies: ['setup'],
    },
  ],
  webServer: [
    {
      command: 'java -jar ../server/target/blog-backend.jar',
      url: `http://127.0.0.1:${API_PORT}/site`,
      stdout: 'ignore',
      env: {
        BLOG_SERVER_PORT: String(API_PORT),
        BLOG_DB_URL: E2E_DB_URL || '',
        BLOG_DB_USERNAME: E2E_DB_USERNAME,
        BLOG_DB_PASSWORD: E2E_DB_PASSWORD,
        BLOG_JWT_SECRET: 'e2e-only',
        BLOG_ADMIN_USERNAMES: 'boss',
        BLOG_CORS_ALLOWED_ORIGINS: baseURL,
        BLOG_SITE_URL: baseURL,
        BLOG_API_URL: `${baseURL}/api`,
        BLOG_WEB_INDEX: 'dist/index.html',
        BLOG_UPLOAD_DIR: 'e2e-results/uploads',
      },
    },
    {
      command: `npx vite preview --host 127.0.0.1 --port ${WEB_PORT} --strictPort`,
      url: baseURL,
      env: { PREVIEW_API: `http://127.0.0.1:${API_PORT}` },
    },
  ],
})
