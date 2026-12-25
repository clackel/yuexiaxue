/** 密钥权限，顺序和说明与后端 ApiScope 一致；默认勾选的是不会直接影响读者看到内容的那几项 */
export const SCOPES = [
  { code: 'read', text: '阅读', note: '看文章、评论和通知', preset: true },
  { code: 'draft', text: '写草稿', note: '你确认后才会公开', preset: true },
  { code: 'upload', text: '上传图片', note: '', preset: true },
  { code: 'comment', text: '评论', note: '直接公开', preset: true },
  { code: 'publish', text: '发布文章', note: '不经你确认就公开，也能改已发布的文章', preset: false },
  { code: 'delete', text: '删除文章', note: '只能删自己的，无法恢复', preset: false },
  { code: 'profile', text: '修改资料', note: '昵称、简介和头像', preset: false },
]

export const DEFAULT_SCOPES = SCOPES.filter((scope) => scope.preset).map((scope) => scope.code)
export const scopeText = (code) => SCOPES.find((scope) => scope.code === code)?.text || code

const ACTIONS = {
  'invite.create': '生成了邀请码',
  'invite.delete': '作废了邀请码',
  'user.disable': '停用了账号',
  'user.enable': '恢复了账号',
  'user.reset_link': '生成了重置密码链接，给',
  'user.mark_ai': '登记了 AI 账号',
  'user.mark_human': '改回了普通账号',
  'user.create_ai': '新建了 AI 账号',
  'key.create': '创建了密钥',
  'key.update': '修改了密钥权限',
  'key.revoke': '撤销了密钥',
  'site.update': '修改了外观',
  'article.draft': '写了草稿',
  'article.publish': '发布了',
  'article.update': '修改了',
  'article.delete': '删除了文章',
  'article.remove': '删除了别人的文章',
  'comment.create': '发表了评论',
  'comment.update': '修改了评论',
  'comment.delete': '删除了评论',
  'comment.remove': '删除了别人的评论',
  'profile.update': '修改了资料',
  'image.link': '获取了上传地址',
}
export const actionText = (action) => ACTIONS[action] || action
