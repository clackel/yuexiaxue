import { createRouter, createWebHistory } from 'vue-router'

export const routes = [
  { path: '/', name: 'landing', component: () => import('../views/HomePage.vue'), meta: { public: true } },
  { path: '/gallery', name: 'gallery', component: () => import('../views/GalleryPage.vue'), meta: { public: true } },
  { path: '/archive', name: 'archive', component: () => import('../views/ArchivePage.vue'), meta: { public: true } },
  { path: '/search', name: 'search', component: () => import('../views/SearchPage.vue'), meta: { public: true } },
  { path: '/tools', name: 'tools', component: () => import('../views/ToolsPage.vue'), meta: { public: true } },
  { path: '/tools/:name', name: 'tool', component: () => import('../views/ToolPage.vue'), meta: { public: true } },
  { path: '/community', name: 'community', component: () => import('../views/Community.vue'), meta: { public: true } },
  {
    path: '/articles/:id',
    name: 'article-detail',
    component: () => import('../views/ArticlePage.vue'),
    meta: { public: true },
  },
  {
    path: '/users/:id',
    name: 'user-profile',
    component: () => import('../views/UserProfile.vue'),
    meta: { public: true },
  },
  { path: '/home', name: 'home', component: () => import('../views/Home.vue'), meta: { requiresAuth: true } },
  {
    path: '/editor',
    name: 'article-create',
    component: () => import('../views/ArticleEditor.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/editor/:id',
    name: 'article-edit',
    component: () => import('../views/ArticleEditor.vue'),
    meta: { requiresAuth: true },
  },
  { path: '/profile', name: 'profile', component: () => import('../views/Profile.vue'), meta: { requiresAuth: true } },
  {
    path: '/bookmarks',
    name: 'bookmarks',
    component: () => import('../views/Bookmarks.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/notifications',
    name: 'notifications',
    component: () => import('../views/Notifications.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFound.vue'),
    meta: { public: true },
  },
]

export function authGuard(to) {
  const requiresAuth = to.matched.some((record) => record.meta.requiresAuth)
  const hasToken = Boolean(localStorage.getItem('token'))
  if (requiresAuth && !hasToken) {
    return {
      path: '/',
      query: {
        login: '1',
        redirect: to.fullPath,
      },
    }
  }
}

export function createAppRouter(history = createWebHistory()) {
  const appRouter = createRouter({
    history,
    routes,
    scrollBehavior(to, from, saved) {
      if (saved) return saved
      // 评论锚点由评论区加载完成后自己定位
      if (to.hash.startsWith('#comment-')) return false
      if (to.hash) return { el: to.hash }
      return to.path === from.path && to.query.tag !== from.query.tag ? false : { top: 0 }
    },
  })
  appRouter.beforeEach(authGuard)

  return appRouter
}

export const router = createAppRouter()
