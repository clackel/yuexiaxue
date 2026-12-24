// 所有后端接口集中在这里。每个函数返回解开后的 data，失败时抛错（错误提示由 utils/request.js 统一弹出）。
import request, { apiData } from '../utils/request'

const get = async (url, params, options) => apiData(await request.get(url, { params, ...options }))
const post = async (url, body = null, options) => apiData(await request.post(url, body, options))
const put = async (url, body) => apiData(await request.put(url, body))
const remove = async (url, options) => apiData(await request.delete(url, options))

export const siteApi = {
  settings: () => get('/site', undefined, { silent: true }),
}

export const articleApi = {
  page: ({ page = 1, pageSize = 12, keyword, tag, sort, scope } = {}) =>
    get('/articles/page', { page, pageSize, keyword: keyword || undefined, tag: tag || undefined, sort, scope }),
  tags: () => get('/articles/tags'),
  archive: () => get('/articles/archive'),
  detail: (id) => get(`/articles/${id}`),
  related: (id) => get(`/articles/${id}/related`, undefined, { silent: true }),
  byAuthor: (authorId) => get(`/articles/user/${authorId}`),
  mine: () => get('/articles/mine'),
  create: (body) => post('/articles', body),
  update: (id, body) => put(`/articles/${id}`, body),
  remove: (id) => remove(`/articles/${id}`),
  toggleLike: (id) => post('/like', null, { params: { articleId: id } }),
  toggleBookmark: (id) => post('/bookmark', null, { params: { articleId: id } }),
}

export const galleryApi = {
  page: ({ page = 1, pageSize = 24 } = {}) => get('/gallery', { page, pageSize }),
}

export const commentApi = {
  page: (articleId, page = 1, pageSize = 10) => get('/comment/list', { articleId, page, pageSize }),
  add: (body) => post('/comment/add', body),
  update: (id, content) => put(`/comment/${id}`, { content }),
  remove: (id) => remove(`/comment/${id}`),
  toggleLike: (id) => post(`/comment/${id}/like`),
}
