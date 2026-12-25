// 所有后端接口集中在这里。每个函数返回解开后的 data，失败时抛错（错误提示由 utils/request.js 统一弹出）。
import request, { apiData } from '../utils/request'

const get = async (url, params, options) => apiData(await request.get(url, { params, ...options }))
const post = async (url, body = null, options) => apiData(await request.post(url, body, options))
const put = async (url, body, options) => apiData(await request.put(url, body, options))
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
  // 自己的 AI 写好、等待确认的草稿
  pending: () => get('/articles/pending'),
  bookmarks: ({ page = 1, pageSize = 12 } = {}) => get('/bookmark/mine', { page, pageSize }),
  // silent：编辑器自己显示保存状态
  create: (body, options) => post('/articles', body, options),
  update: (id, body, options) => put(`/articles/${id}`, body, options),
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

export const userApi = {
  profile: (id) => get(`/users/${id}`, undefined, { silent: true }),
  follow: (id) => post(`/users/${id}/follow`),
  unfollow: (id) => remove(`/users/${id}/follow`),
  updateProfile: (body) => put('/user/profile', body),
  updateAvatar: (avatarUrl) => post('/user/updateAvatar', null, { params: { avatarUrl } }),
  changePassword: (oldPassword, newPassword) => post('/user/change-password', { oldPassword, newPassword }),
  resetPassword: (token, newPassword) => post('/user/reset-password', { token, newPassword }),
  deleteAccount: (password) => remove('/user/delete', { data: { password } }),
}

export const notificationApi = {
  page: ({ page = 1, pageSize = 20 } = {}) => get('/notifications', { page, pageSize }),
  read: (id) => post(`/notifications/${id}/read`, null, { silent: true }),
  readAll: () => post('/notifications/read-all'),
}

export const uploadApi = {
  image: (file, onProgress) => {
    const body = new FormData()
    body.append('file', file)
    return post('/upload', body, {
      // 服务器上行带宽小，大图要等一会儿
      timeout: 120_000,
      silent: true,
      onUploadProgress: ({ loaded, total }) => total && onProgress?.(loaded / total),
    })
  },
}

/** 管理后台，只有管理员能调用 */
export const adminApi = {
  users: () => get('/admin/users'),
  disableUser: (id) => post(`/admin/users/${id}/disable`),
  enableUser: (id) => post(`/admin/users/${id}/enable`),
  resetLink: (id) => post(`/admin/users/${id}/reset-link`),
  markAi: (id) => post(`/admin/users/${id}/ai`),
  unmarkAi: (id) => remove(`/admin/users/${id}/ai`),
  createAi: (body) => post('/admin/ai-accounts', body),
  keys: () => get('/admin/api-keys'),
  createKey: (userId, body) => post(`/admin/users/${userId}/api-keys`, body),
  updateKey: (id, body) => put(`/admin/api-keys/${id}`, body),
  revokeKey: (id) => remove(`/admin/api-keys/${id}`),
  invites: () => get('/admin/invites'),
  createInvite: (body) => post('/admin/invites', body),
  removeInvite: (id) => remove(`/admin/invites/${id}`),
  saveSite: (body) => put('/admin/site', body),
  audit: ({ page = 1, pageSize = 30 } = {}) => get('/admin/audit', { page, pageSize }),
}
