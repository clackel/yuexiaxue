import { readFileSync } from 'node:fs'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// vite preview 用正式构建的文件，按线上 Nginx 的规则转发并使用同样的安全限制
const api = process.env.PREVIEW_API || 'http://127.0.0.1:4000'
const contentSecurityPolicy = () =>
  readFileSync(new URL('../deploy/nginx/yuexiaxue.conf', import.meta.url), 'utf8').match(
    /Content-Security-Policy "([^"]+)"/
  )[1]

// https://vite.dev/config/
export default defineConfig(({ isPreview }) => ({
  plugins: [vue()],
  server: {
    host: '127.0.0.1',
    port: 3000,
  },
  preview: {
    headers: isPreview ? { 'Content-Security-Policy': contentSecurityPolicy() } : {},
    proxy: {
      '/api/': { target: api, rewrite: (path) => path.replace(/^\/api/, '') },
      '^/(mcp|feed\\.xml|sitemap\\.xml|robots\\.txt)$': api,
      '^/articles/\\d+$': { target: api, rewrite: (path) => `/pages${path}` },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    include: ['src/**/*.test.js'],
  },
}))
