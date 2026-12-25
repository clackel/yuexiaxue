import { afterEach, describe, expect, it } from 'vitest'
import { createMemoryHistory } from 'vue-router'
import { authGuard, createAppRouter, routes } from './index'

const protectedRoute = {
  fullPath: '/editor/12',
  matched: [{ meta: { requiresAuth: true } }],
}

const publicRoute = {
  fullPath: '/articles/3',
  matched: [{ meta: { public: true } }],
}

afterEach(() => localStorage.clear())

describe('Route authentication guard', () => {
  it('keeps public reading available to visitors', () => {
    expect(authGuard(publicRoute)).toBeUndefined()
  })

  it('redirects anonymous writers to the global login flow', () => {
    expect(authGuard(protectedRoute)).toEqual({
      path: '/',
      query: {
        login: '1',
        redirect: '/editor/12',
      },
    })
  })

  it('keeps personal pages behind login', () => {
    const privateNames = routes.filter((route) => route.meta?.requiresAuth).map((route) => route.name)
    expect(privateNames).toEqual(
      expect.arrayContaining(['editor', 'my', 'settings', 'notifications', 'bookmarks', 'following', 'admin'])
    )
  })

  it('allows authenticated users into private pages', () => {
    localStorage.setItem('token', 'valid-token')
    expect(authGuard(protectedRoute)).toBeUndefined()
  })

  it('keeps old addresses working', () => {
    const { resolve } = createAppRouter(createMemoryHistory())
    const target = (path) => {
      const { redirect } = resolve(path).matched[0]
      return typeof redirect === 'function' ? redirect(resolve(path)) : redirect
    }

    expect(target('/community?q=雪&sort=likes')).toEqual({ path: '/search', query: { q: '雪' } })
    expect(target('/community?tag=日记')).toEqual({ path: '/', query: { tag: '日记' } })
    expect(target('/community?scope=following')).toEqual({ path: '/following', query: {} })
    expect(target('/community')).toEqual({ path: '/', query: {} })
    expect(target('/home')).toBe('/my')
    expect(target('/profile')).toBe('/settings')
  })
})
