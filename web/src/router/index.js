import { createRouter, createWebHistory } from 'vue-router'

const page = (path, name, component, meta = {}) => ({ path, name, component, meta })
const login = { requiresAuth: true }

/** 改版前的 /community 同时负责列表、搜索和关注动态 */
function communityRedirect({ query: { q, tag, scope } }) {
  if (q) return { path: '/search', query: { q } }
  if (scope === 'following') return { path: '/following', query: {} }
  return { path: '/', query: tag ? { tag } : {} }
}

export const routes = [
  page('/', 'home', () => import('../views/HomePage.vue')),
  page('/gallery', 'gallery', () => import('../views/GalleryPage.vue')),
  page('/archive', 'archive', () => import('../views/ArchivePage.vue')),
  page('/search', 'search', () => import('../views/SearchPage.vue')),
  page('/tools', 'tools', () => import('../views/ToolsPage.vue')),
  page('/tools/:name', 'tool', () => import('../views/ToolPage.vue')),
  page('/articles/:id', 'article', () => import('../views/ArticlePage.vue')),
  page('/users/:id', 'user', () => import('../views/UserPage.vue')),
  page('/reset', 'reset', () => import('../views/ResetPage.vue')),

  // 新文章和已有文章共用一条路由：第一次存草稿后地址会变，页面不能重新加载
  page('/editor/:id(\\d+)?', 'editor', () => import('../views/EditorPage.vue'), login),
  page('/my', 'my', () => import('../views/MyPage.vue'), login),
  page('/bookmarks', 'bookmarks', () => import('../views/BookmarksPage.vue'), login),
  page('/following', 'following', () => import('../views/FollowingPage.vue'), login),
  page('/notifications', 'notifications', () => import('../views/NotificationsPage.vue'), login),
  page('/settings', 'settings', () => import('../views/SettingsPage.vue'), login),
  page('/admin/:section?', 'admin', () => import('../views/admin/AdminPage.vue'), login),

  // 改版前的地址
  { path: '/community', redirect: communityRedirect },
  { path: '/home', redirect: '/my' },
  { path: '/profile', redirect: '/settings' },

  page('/:pathMatch(.*)*', 'not-found', () => import('../views/NotFound.vue')),
]

export function authGuard(to) {
  const requiresAuth = to.matched.some((record) => record.meta.requiresAuth)
  if (requiresAuth && !localStorage.getItem('token')) {
    return { path: '/', query: { login: '1', redirect: to.fullPath } }
  }
}

export function createAppRouter(history = createWebHistory()) {
  const appRouter = createRouter({
    history,
    routes,
    scrollBehavior(to, from, saved) {
      if (saved) return saved
      // 评论锚点由评论区加载完成后自己定位；/reset 的 # 后面是令牌，不是锚点
      if (to.hash.startsWith('#comment-') || to.name === 'reset') return false
      if (to.hash) return { el: to.hash }
      return to.path === from.path && to.query.tag !== from.query.tag ? false : { top: 0 }
    },
  })
  appRouter.beforeEach(authGuard)

  return appRouter
}

export const router = createAppRouter()
