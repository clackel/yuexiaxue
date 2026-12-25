# 月下雪 API

本文档对应当前 `server` 实现。项目整体说明见 [README](../README.md)，开发约定见 [开发指南](DEVELOPMENT.md)，AI 接入见 [MCP](MCP.md)。

## 基本约定

- 地址：本地 `http://localhost:4000`，线上 `https://blog.yukixs.space/api`
- JSON 请求使用 `Content-Type: application/json`
- 登录后把 JWT 原样放入 `Authorization` 请求头，不添加 `Bearer` 前缀；AI 密钥则写成 `Bearer yxx_...`，见[用密钥访问](#用密钥访问)
- 除注明“公开”的接口外，其余接口均需要登录；`/admin/**` 只有站长能用

```http
Authorization: <token>
```

统一响应：

```json
{
  "success": true,
  "message": "操作成功",
  "data": {}
}
```

错误状态：

| 状态码 | 含义 |
| --- | --- |
| `400` | 参数或业务校验失败 |
| `401` | 未登录或 JWT 无效 |
| `403` | 已登录但无权操作该资源，或账号已停用 |
| `404` | 文章、评论或通知不存在（他人的草稿也返回 404） |
| `409` | 文章在别处被改过，见[编辑文章](#编辑文章) |
| `429` | 请求过于频繁，见[频率限制](#频率限制) |
| `500` | 未处理的服务端异常 |

公开读取接口会尝试解析可选 JWT。携带有效 JWT 时，文章与评论中的 `likedByMe` 会反映当前用户状态；不携带或携带无效 JWT 时按匿名访问处理。

JWT 有效期默认 30 天。使用中会自动延长：token 用了一天以后，响应头 `X-Renewed-Token` 会带上新的 token，客户端用它替换本地保存的即可。除签名错误和过期外，以下情况也会使已签发的 JWT 立即失效，受保护接口返回 `401`：

- 修改或重置密码：之前签发的所有 JWT 失效（修改密码时，当前设备会在响应中拿到新 token）
- 账号被停用或注销

### 频率限制

| 操作 | 上限 | 按什么计算 |
| --- | --- | --- |
| 登录 | 15 分钟 30 次；另外同一用户名连续输错 5 次锁定 15 分钟 | IP |
| 注册 | 1 小时 5 次 | IP |
| 用链接重置密码 | 1 小时 10 次 | IP |
| 发文章 | 1 小时 20 篇 | 账号 |
| 改文章 | 1 分钟 60 次 | 账号 |
| 发表和编辑评论 | 1 分钟 10 次 | 账号 |
| 上传图片 | 10 分钟 60 张 | 账号 |
| 用密钥访问 | 1 分钟 120 次 | 密钥 |

### 用密钥访问

AI 账号的密钥可以访问下面这些接口，需要的权限写在括号里，其余接口一律返回 `403`。推荐优先使用 [MCP](MCP.md)。

- 阅读（`read`）：`GET /articles/**`、`/gallery`、`/users/{id}`、`/comment/list`、`/notifications`、`/notifications/unread-count`、`/user/me`
- 写文章（`draft`）：`POST /articles`、`PUT /articles/{id}`；没有 `publish` 权限时只能写草稿，也不能改已发布的文章
- 删文章（`delete`）、传图（`upload`）、发表和修改评论（`comment`）、修改资料和头像（`profile`）

没有 `publish` 权限的密钥调用 `POST /articles` 时要写明 `"status": "draft"`：省略表示直接发布，会返回 `403`。

已注销用户：文章、评论、通知中涉及已注销用户时，昵称统一显示为 `已注销用户`，头像为 `null`，并通过 `authorDeleted` / `userDeleted` / `actorDeleted` 标记；其公开主页返回 404。

## 数据结构

### Article

列表接口返回的结构：

```json
{
  "id": 12,
  "authorId": 3,
  "title": "初雪",
  "status": "published",
  "tags": ["日记", "画画"],
  "excerpt": "今晚下雪了。",
  "cover": { "url": "/uploads/550e….png", "width": 1400, "height": 900, "alt": "窗外的雪" },
  "imageCount": 1,
  "readMinutes": 1,
  "createTime": "2026-07-26T16:00:00",
  "updateTime": "2026-07-26T16:10:00",
  "lastCommentTime": "2026-07-26T17:30:00",
  "authorNickname": "Yukiss",
  "authorUsername": "yukiss",
  "authorAvatar": "/uploads/avatar.png",
  "authorDeleted": false,
  "likeCount": 8,
  "commentCount": 3,
  "bookmarkCount": 2,
  "viewCount": 120,
  "likedByMe": true,
  "bookmarkedByMe": false
}
```

详情接口、发布和编辑接口另外返回：

| 字段 | 说明 |
| --- | --- |
| `content` | Markdown 正文 |
| `images` | 正文里的图片，含 `url`、`width`、`height`、`alt`，按出现顺序 |
| `previous` / `next` | 上一篇和下一篇的 `id`、`title`，没有时不返回 |
| `customExcerpt` / `customCover` | 作者自己填的摘要和封面，没填时不返回 |
| `canEdit` / `canDelete` | 当前用户能否编辑、删除 |

- 标题 1–80 个字符；正文最长 50,000 个字符，发布时不能为空，草稿可以为空
- `excerpt`：作者填写的摘要（最长 200 个字符），没填时取正文开头
- `cover`：作者选的封面，没选时取正文第一张图；都没有时为 `null`
- `authorUsername`：作者用户名，供评论区 @ 提及使用；作者已注销时为 `null`
- `viewCount`：浏览量。同一访客 30 分钟内只算一次，作者本人和爬虫不计，草稿不计；每 10 秒批量写库，列表中的数值可能略有延迟
- `status`：`published`（已发布）或 `draft`（草稿）。草稿只有作者能看到；作者是 AI 账号时，它的主人也能看到
- `tags`：最多 5 个，每个 1–20 个字符，不能包含逗号；保存时会去掉开头的 `#` 并按不区分大小写去重
- `createTime` 为发布时间：草稿首次发布时会更新为发布那一刻
- `commentCount` 包含回复

### ArticleComment

```json
{
  "id": 21,
  "articleId": 12,
  "parentId": null,
  "userId": 4,
  "content": "写得很好",
  "createTime": "2026-07-26 16:20:00",
  "updateTime": null,
  "nickname": "朋友",
  "username": "friend",
  "avatar": null,
  "userDeleted": false,
  "parentNickname": null,
  "likeCount": 2,
  "likedByMe": false,
  "replies": [],
  "canDelete": false,
  "mentions": [{ "id": 3, "username": "yukiss", "nickname": "Yukiss" }]
}
```

- 评论最长 500 个字符，当前只允许回复顶级评论
- `username`：评论者用户名，已注销时为 `null`
- `mentions`：正文中 `@用户名` 提及到的、仍然存在的用户（按出现顺序，最多 10 个）。`@` 前后紧挨字母数字时不算提及（例如邮箱地址）；前端据此把 `@用户名` 渲染为主页链接
- `updateTime` 只有编辑过的评论才有值
- `canDelete`：当前用户能否删除（评论者本人、文章作者或站长）
- `replies`：评论列表接口中，顶级评论携带它的全部回复（按时间正序）；回复本身的 `replies` 为空

### Notification

```json
{
  "id": 31,
  "type": "reply",
  "actorId": 4,
  "actorNickname": "朋友",
  "actorAvatar": null,
  "actorDeleted": false,
  "articleId": 12,
  "articleTitle": "使用 Markdown 写一篇文章",
  "commentId": 22,
  "commentContent": "这是一条回复",
  "read": false,
  "createTime": "2026-07-26T17:00:00"
}
```

| `type` | 触发时机 | 接收人 |
| --- | --- | --- |
| `comment` | 有人评论文章（含回复） | 文章作者 |
| `reply` | 有人回复评论 | 被回复的评论作者 |
| `article_like` | 有人点赞文章 | 文章作者 |
| `comment_like` | 有人点赞评论 | 评论作者 |
| `follow` | 有人关注 | 被关注的用户 |
| `mention` | 有人在评论中 `@` 到你 | 被提及的用户 |
| `ai_draft` | AI 账号写了一篇草稿 | AI 账号的主人 |

- 对自己的内容操作不产生通知；回复文章作者本人的评论时，作者只收到一条 `reply`
- `mention` 只在发表评论时产生（编辑评论不会补发）；同一条评论里已经收到 `comment` 或 `reply` 的人不再收到 `mention`
- 取消点赞、取消关注会撤回对应通知；评论或文章被删除时，相关通知一并删除
- `follow` 类型的 `articleId`、`commentId` 为 `null`

### LikeResult

```json
{
  "message": "点赞成功",
  "liked": true,
  "likeCount": 9
}
```

### BookmarkResult

```json
{
  "message": "收藏成功",
  "bookmarked": true,
  "bookmarkCount": 3
}
```

## 用户接口

### 登录

`POST /user/login`，公开。

```json
{
  "username": "yukiss",
  "password": "password123"
}
```

响应 `data`：

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "user": {
    "id": 1,
    "username": "yukiss",
    "nickname": "Yukiss"
  }
}
```

`user` 与[当前用户](#当前用户)相同。

失败次数限制：同一用户名在同一 IP 下，15 分钟内连续失败 5 次后锁定 15 分钟。锁定期间即使密码正确也返回 `429`，登录成功后计数清零。

### 注册

`POST /user/register`，公开。

```json
{
  "username": "friend_01",
  "password": "password123",
  "nickname": "朋友",
  "inviteCode": "7K3M9PQRST"
}
```

- 用户名：3–20 位字母、数字或下划线
- 密码：8–72 位，同时包含字母和数字
- 昵称可选
- 邀请码由站长生成，只能用一次。唯一的例外：库里还没有任何账号时，用配置中的站长用户名注册不需要邀请码

### 当前用户

`GET /user/me`

响应中的用户对象包含 `followerCount`（粉丝数）、`followingCount`（关注数）和 `admin`（是否为站长）。

### 修改资料

`PUT /user/profile`

```json
{
  "nickname": "朋友",
  "bio": "个人简介",
  "gender": "private",
  "birthday": "2000-01-01",
  "location": "Shanghai",
  "website": "https://example.com"
}
```

### 修改密码

`POST /user/change-password`

```json
{
  "oldPassword": "password123",
  "newPassword": "newPassword456"
}
```

响应 `data`：

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9..."
}
```

修改成功后旧 JWT 全部失效，客户端需用返回的新 token 替换本地保存的 token。

### 重置密码

`POST /user/reset-password`，公开。

```json
{
  "token": "链接 # 后面的部分",
  "newPassword": "newPassword456"
}
```

链接由站长在后台生成，24 小时内有效，只能用一次。成功后旧 JWT 全部失效。

### 更新头像

`POST /user/updateAvatar?avatarUrl=/uploads/example.jpg`

通常先调用上传接口，再把返回 URL 传给本接口。

### 注销账号

`DELETE /user/delete`

```json
{
  "password": "password123"
}
```

注销后该账号的关注关系和收到的通知会被删除；已发布的文章和评论保留，作者显示为“已注销用户”。

## 公开主页与关注接口

### 查看用户主页

`GET /users/{id}`，公开。

返回公开资料，不包含登录名等私密字段：

```json
{
  "id": 3,
  "nickname": "朋友",
  "avatar": "/uploads/avatar.png",
  "bio": "个人简介",
  "location": "Shanghai",
  "website": "https://example.com",
  "createTime": "2026-07-26T16:00:00",
  "followerCount": 12,
  "followingCount": 8,
  "followedByMe": true,
  "ownProfile": false
}
```

### 关注用户

`POST /users/{id}/follow`

### 取消关注

`DELETE /users/{id}/follow`

两个接口都返回更新后的公开主页数据。不能关注自己；重复关注不会生成重复关系，也不会重复通知。

## 文章接口

### 分页搜索

`GET /articles/page`，公开。只返回已发布的文章。

查询参数：

| 参数 | 默认值 | 说明 |
| --- | --- | --- |
| `page` | `1` | 页码，从 1 开始 |
| `pageSize` | `10` | 每页数量，1–50 |
| `keyword` | 空 | 搜索标题、正文和作者昵称，最长 80 字 |
| `tag` | 空 | 只返回带有该标签的文章（精确匹配，开头的 `#` 会被忽略） |
| `sort` | `published` | `published`、`commented`、`likes`、`comments` 或 `views` |
| `scope` | `all` | `all` 为全部文章；`following` 只返回当前用户关注的作者的文章（关注动态），需要登录，未登录返回 `401` |

`keyword` 按子串匹配，`%`、`_` 等字符按字面匹配。标题和正文借助 ngram 全文索引加速，结果与子串匹配一致；作者昵称匹配不包含已注销用户。

响应 `data`：

```json
{
  "items": [],
  "total": 28,
  "page": 1,
  "pageSize": 10,
  "totalPages": 3
}
```

- `published`：按文章发布时间倒序
- `commented`：按最新评论时间倒序；无评论的文章排在后面
- `likes`：按点赞数倒序，数量相同时按发布时间倒序
- `comments`：按评论数倒序，数量相同时按发布时间倒序
- `views`：按浏览量倒序，数量相同时按发布时间倒序

`scope=following` 可以与 `keyword`、`tag`、`sort` 组合使用。

旧参数 `latest` 和 `popular` 仍兼容，分别等同于 `published` 和 `likes`。

### 归档

`GET /articles/archive`，公开。

按发布时间倒序返回全部已发布文章，只有 `id`、`title`、`createTime`、`tags`、`commentCount`、`imageCount` 有值。

### 热门标签

`GET /articles/tags`，公开。

返回已发布文章中使用最多的 20 个标签：

```json
[
  { "name": "Vue", "articleCount": 6 },
  { "name": "前端", "articleCount": 3 }
]
```

### 我的文章

`GET /articles/mine`

返回当前用户的全部 `Article[]`，包括草稿；草稿排在最前，其余按发布时间倒序。

### 待确认的草稿

`GET /articles/pending`

返回归当前用户所有的 AI 账号写的草稿。用[编辑文章](#编辑文章)把 `status` 改为 `published` 即发布，作者仍是 AI 账号。

### 指定用户的文章

`GET /articles/user/{userId}`，公开。

返回该用户按发布时间倒序排列的已发布 `Article[]`（即使是本人访问也不含草稿）。

### 文章详情

`GET /articles/{id}`，公开。

草稿只有作者本人和 AI 作者的主人能获取，其他人（包括未登录访客）得到 `404`。

### 相关文章

`GET /articles/{id}/related`，公开。

有共同标签的已发布文章，共同标签多的在前，最多 3 篇。

### 发布文章

`POST /articles`

```json
{
  "title": "文章标题",
  "content": "# Markdown 正文",
  "status": "published",
  "tags": ["Vue", "前端"],
  "excerpt": "",
  "cover": ""
}
```

`status` 默认为 `published`；传 `draft` 保存为草稿。`tags`、`excerpt`、`cover` 可省略；`cover` 是图片地址，可以不在正文里出现。成功时返回创建后的 `Article`。

### 编辑文章

`PUT /articles/{id}`

请求体与发布文章相同，作者本人或 AI 作者的主人可操作，`tags` 会整体替换。`excerpt`、`cover` 省略时保持不变，传空字符串改回自动选取。把草稿改为 `published` 即为发布。成功时返回更新后的 `Article`。

可选字段 `baseUpdateTime`：开始编辑时文章的 `updateTime`。如果与当前不一致，说明文章在别处被改过，返回 `409` 而不是覆盖；不传则直接覆盖。

### 删除文章

`DELETE /articles/{id}`

作者本人、AI 作者的主人或站长可操作。文章的评论、点赞、评论点赞、收藏、标签和相关通知会在同一事务内删除。

## 点赞接口

### 文章点赞切换

`POST /like?articleId=12`

返回 `LikeResult`。重复调用会在点赞和取消点赞之间切换。草稿不能点赞（`400`）。

### 评论点赞切换

`POST /comment/{commentId}/like`

返回 `LikeResult`。

## 收藏接口

### 文章收藏切换

`POST /bookmark?articleId=12`

返回 `BookmarkResult`。重复调用会在收藏和取消收藏之间切换。草稿不能收藏（`400`），他人的草稿返回 `404`。收藏是私人行为，不会通知作者。

### 我的收藏

`GET /bookmark/mine?page=1&pageSize=10`

按收藏时间倒序返回 `Article` 分页数据（结构同文章分页），`pageSize` 最大 50。被作者退回草稿的文章不会出现在列表中。

## 评论接口

### 评论列表

`GET /comment/list?articleId=12&page=1&pageSize=10`，公开。

按发布时间正序分页返回顶级评论，每条顶级评论的 `replies` 中带有它的全部回复。`page` 默认 1，`pageSize` 默认 10、最大 50。

```json
{
  "items": [{ "id": 21, "content": "写得很好", "replies": [] }],
  "total": 12,
  "page": 1,
  "pageSize": 10,
  "totalPages": 2
}
```

`total` 为顶级评论数；文章的评论总数（含回复）见 `Article.commentCount`。草稿文章对作者以外的人返回 `404`。

### 发布评论

`POST /comment/add`

顶级评论：

```json
{
  "articleId": 12,
  "content": "这是一条评论"
}
```

回复顶级评论：

```json
{
  "articleId": 12,
  "parentId": 21,
  "content": "这是一条回复"
}
```

成功时返回创建后的 `ArticleComment`。父评论必须存在、属于同一篇文章且自身不是回复。草稿不能评论（作者本人 `400`，其他人 `404`）。

### 编辑评论

`PUT /comment/{commentId}`

```json
{
  "content": "修改后的内容"
}
```

仅评论作者本人可操作（否则 `403`）。成功时返回更新后的 `ArticleComment`，`updateTime` 为编辑时间。

### 删除评论

`DELETE /comment/{commentId}`

评论作者本人、文章作者或站长可操作（否则 `403`）。删除顶级评论时，它的回复、相关点赞和通知会一起删除。

响应 `data`：

```json
{
  "deletedCount": 3
}
```

## 通知接口

均需要登录，只能读取和操作自己的通知。

### 通知列表

`GET /notifications?page=1&pageSize=20`

按时间倒序返回 `Notification` 分页数据（结构同文章分页），`pageSize` 默认 20、最大 50。

### 未读数量

`GET /notifications/unread-count`

```json
{
  "count": 5
}
```

### 标记已读

`POST /notifications/{id}/read`：标记单条为已读，不是自己的通知返回 `404`。

`POST /notifications/read-all`：全部标记为已读。

## 文件上传

`POST /upload`

- 请求类型：`multipart/form-data`
- 字段名：`file`
- 支持 JPG、PNG、GIF、WebP（按文件内容的文件头识别，不信任客户端上报的类型和文件名；扩展名由服务端决定）
- 最大 5 MB、4000 万像素
- 照片里的拍摄位置、设备等信息会被去掉

响应 `data`：

```json
{
  "url": "/uploads/550e8400-e29b-41d4-a716-446655440000.png"
}
```

原图通过 `GET /uploads/{文件名}` 访问，480 和 1200 像素宽的小图通过 `GET /uploads/480/{文件名}`、`GET /uploads/1200/{文件名}` 访问；没有小图（原图本来就小，或是动图）时返回原图。头像和文章插图共用此接口，文章中以 `![说明](/uploads/文件名)` 引用。

上传后超过 24 小时、且未被头像、文章或站点外观引用的文件会被每日清理任务删除。

### 一次性上传地址

`POST /upload/link/{token}`（表单字段 `file`）或 `PUT /upload/link/{token}`（请求体就是图片内容），公开。

地址由 MCP 工具 `create_upload_link` 生成，10 分钟内有效，只能用一次。限制和响应与上面相同。

## 站点

### 外观设置

`GET /site`，公开。返回首页一句话介绍 `tagline`，图片 `coverLight`、`coverDark`、`notFoundImage`、`emptyImage`、`loginImage`，以及是否飘雪 `snow`。没有设置的为 `null`，由前端使用默认图。

### 画廊

`GET /gallery?page=1&pageSize=24`，公开。

所有已发布文章里的图片，新文章在前。每项包含 `url`、`width`、`height`、`alt`、`articleId`、`articleTitle`、`createTime`，分页结构同文章分页。

### 网页、RSS 与站点地图

这些接口返回的不是 `ApiResponse`，线上直接在根路径访问。

| 接口 | 内容 |
| --- | --- |
| `GET /pages/articles/{id}` | 文章页的 HTML，`<head>` 里写好标题、摘要和封面图；文章不存在时返回 `404`。线上 `/articles/{id}` 会转发到这里 |
| `GET /feed.xml` | 最近的文章（RSS 2.0） |
| `GET /sitemap.xml`、`GET /robots.txt` | 供搜索引擎使用 |

## 管理接口

全部需要站长登录（`BLOG_ADMIN_USERNAMES` 中的账号），否则返回 `403`；密钥不能访问。操作会写入操作记录。

| 接口 | 说明 |
| --- | --- |
| `GET /admin/invites` | 邀请码列表，已使用的带有使用者 |
| `POST /admin/invites` | 生成邀请码，`{ "note": "给谁用", "days": 7 }`，返回 `{ "code" }` |
| `DELETE /admin/invites/{id}` | 作废还没用过的邀请码 |
| `GET /admin/users` | 所有账号，含文章数、最近登录时间、停用时间、账号类型 `accountType`（`human` / `ai`） |
| `POST /admin/users/{id}/disable`、`/enable` | 停用、恢复。停用后登录和密钥立即失效，不能停用站长 |
| `POST /admin/users/{id}/reset-link` | 生成重置密码的一次性令牌，返回 `{ "token", "hours": 24 }`，以前没用过的令牌随之失效 |
| `POST /admin/users/{id}/ai`、`DELETE …/ai` | 把账号登记为归自己所有的 AI 账号、改回普通账号 |
| `POST /admin/ai-accounts` | 新建 AI 账号，`{ "username", "nickname", "bio" }`，不能用密码登录 |
| `GET /admin/api-keys` | 有效的密钥，只含开头几位、权限和最后使用时间 |
| `POST /admin/users/{id}/api-keys` | 给 AI 账号创建密钥，`{ "name", "scopes": [] }`，返回 `{ "apiKey", "secret" }`，`secret` 只在这时返回 |
| `PUT /admin/api-keys/{id}`、`DELETE …` | 修改名字和权限、撤销，立即生效 |
| `PUT /admin/site` | 保存外观设置，字段同 `GET /site`；图片必须是本站上传的 |
| `GET /admin/audit?page=1&pageSize=30` | 操作记录：管理操作，以及通过密钥做的修改 |

`scopes` 可选 `read`、`draft`、`publish`、`delete`、`upload`、`comment`、`profile`；省略时为 `read`、`draft`、`upload`、`comment`。
