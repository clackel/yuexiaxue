# 开发指南

本文档面向参与开发的人，说明配置项、整体架构、编码约定、测试与构建方式。接口细节见 [API.md](API.md)，AI 接入见 [MCP.md](MCP.md)。

## 配置项

后端配置位于 `server/src/main/resources/application.yml`，所有值都可以通过下列变量覆盖。变量来源按优先级从高到低：

1. 系统 / 终端环境变量
2. `server/.env`（通过 `spring.config.import: optional:file:.env[.properties]` 读取，路径相对于启动目录，文件不存在时忽略；格式为 properties，即 `KEY=VALUE`，值不需要加引号）
3. `application.yml` 中的默认值

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `BLOG_SERVER_ADDRESS` | `127.0.0.1` | 监听地址，默认只接受本机连接，由 Nginx 对外 |
| `BLOG_SERVER_PORT` | `4000` | 后端端口 |
| `BLOG_DB_URL` | `jdbc:mysql://localhost:3306/my_blog_db?createDatabaseIfNotExist=true&serverTimezone=GMT%2B8` | 数据库连接，库不存在时自动创建 |
| `BLOG_DB_USERNAME` | `root` | 数据库用户名 |
| `BLOG_DB_PASSWORD` | 空 | 数据库密码 |
| `BLOG_UPLOAD_DIR` | `${user.dir}/../uploads` | 上传文件目录，对外映射为 `/uploads/**` |
| `BLOG_ADMIN_USERNAMES` | 空 | 站长的用户名，多个用逗号分隔 |
| `BLOG_SITE_URL` | `http://localhost:3000` | 网站地址，用于分享信息、RSS 和站点地图 |
| `BLOG_API_URL` | `http://localhost:4000` | 接口地址，用于一次性上传地址和分享图 |
| `BLOG_WEB_INDEX` | `../web/dist/index.html` | 前端构建出的 `index.html`，文章页在它的基础上写入标题和封面 |
| `BLOG_JWT_SECRET` | 空 | JWT 签名密钥。留空时每次启动随机生成，重启后需要重新登录 |
| `BLOG_JWT_EXPIRATION_HOURS` | `720` | JWT 有效期（小时），使用中会自动延长 |
| `BLOG_CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://127.0.0.1:3000` | 允许跨域的前端地址，逗号分隔 |
| `BLOG_LOG_LEVEL` | `info` | `moon.yukiss` 包的日志级别 |

前端只有一个变量：`VITE_API_BASE_URL`，默认 `http://localhost:4000`。

新装的空库没有账号，也就没有人能生成邀请码：先设置 `BLOG_ADMIN_USERNAMES`，再用这个用户名注册，第一个账号不需要邀请码。

## 后端架构

包根为 `moon.yukiss`，按层组织：

```text
controller → service（接口）→ service/impl → mapper → MySQL
```

| 包 | 职责 |
| --- | --- |
| `controller` | 路由与参数校验，返回 `ApiResponse` |
| `service` / `service/impl` | 业务逻辑与权限判断 |
| `mapper` | MyBatis 接口；复杂 SQL 放在 `resources/mapper/*.xml` |
| `dto` / `entity` | 请求对象 / 数据库实体 |
| `common` | 统一响应、分页结果、业务异常、全局异常处理 |
| `config` | Web 配置（CORS、拦截器、图片）、站长判断 `AdminPolicy`、启动时给旧文章补摘要和小图 |
| `interceptors` | 登录和密钥 `LoginInterceptor`、密钥能访问的接口 `ApiKeyRules`、后台 `AdminInterceptor` |
| `mcp` | 给 AI 用的 MCP 工具，直接调用 service |
| `utils` | JWT、密码哈希、`ThreadLocalUtil`、`CurrentUser`（当前用户和密钥权限）、`ArticleText`（从 Markdown 提取摘要、图片和阅读时间）、`ImageFile`（缩放图片、去掉元数据） |

### 表结构管理

表结构由 [Flyway](https://documentation.red-gate.com/flyway) 管理，文件在 `server/src/main/resources/db/migration/`，后端启动时自动执行。

- **改表结构时新增一个 `V3__说明.sql` 这样的文件，不要修改已经上线的文件**：Flyway 会校验旧文件的内容，改了就无法启动。
- `V1` 是引入 Flyway 之前的结构。没有 Flyway 记录的旧库会被标记为 V1，从 V2 开始执行。
- 只新增表和字段，不删不改旧的，这样新版本有问题时可以直接换回旧程序。
- 全文索引 `ft_article_title_content` 使用 ngram 分词。默认停用词表中有 `a`、`i` 等单字母，而 ngram 会丢弃“包含”停用词的词元，所以建索引（包括恢复备份）时要先执行 `SET SESSION innodb_ft_enable_stopword = OFF`。

### 文章、草稿与标签

- `article.status` 为 `published` 或 `draft`。可见性统一在 service 中判断：草稿对其他人一律表现为 404（`Article.isVisibleTo`、各服务中的 `requireVisibleArticle`），公开列表的 SQL 只查 `published`。唯一的例外是 AI 账号的主人，可以查看、修改、发布和删除它的草稿（`Article.isManagedBy`）。
- 列表不返回正文。保存文章时 `ArticleSummarizer` 从正文提取摘要、阅读时间和图片，存到 `article` 和 `article_image`；`position = 0` 的图是作者另选的封面，从 1 开始是正文里的图。
- 编辑器带上 `baseUpdateTime`，与数据库不一致时返回 409，避免两台设备互相覆盖。
- 草稿首次发布时，`ArticleMapper.update` 把 `create_time` 改为发布时间（`create_time` 的赋值必须写在 `status` 之前）。
- 标签存放在 `article_tag`，查询时用 `GROUP_CONCAT` 拼成逗号分隔的 `tagNames`，再由 `Article.getTags()` 拆分，因此标签不允许包含逗号。保存时整体替换。

### 冗余计数

`article.like_count`、`comment_count`、`bookmark_count`、`last_comment_time` 是冗余字段，供列表展示和排序使用，避免每行都做子查询。点赞、收藏、评论、删除评论之后，在同一事务内调用 `ArticleMapper.refreshLikeCount` / `refreshBookmarkCount` / `refreshCommentStats` **从源表重新统计**，而不是加一减一，避免并发下出错。评论的点赞数仍为实时统计。

`article.view_count` 是例外：浏览量没有源表，由 `ArticleViewService` 在内存（`ConcurrentHashMap<Integer, LongAdder>`）中累计，定时任务每 10 秒（`app.view-count.flush-interval-ms`）把增量批量 `UPDATE ... view_count = view_count + delta` 写入，进程关闭时也会刷新一次。作者查看自己的文章、查看草稿和爬虫访问都不计数，同一访客 30 分钟内只算一次；文章详情接口返回的 `viewCount` 会加上尚未写库的增量。进程异常退出最多丢失一个刷新周期的浏览量。

### 收藏与关注动态

- 收藏存放在 `article_bookmark`（`user_id + article_id` 唯一），实现方式与点赞相同（`ArticleBookmarkServiceImpl`），但不发通知。文章删除时一并删除收藏；账号注销不处理收藏记录（与点赞一致）。
- 关注动态复用分页搜索接口：`GET /articles/page?scope=following` 时 service 调用 `CurrentUser.requireId()` 拿到 `followerId` 传给 `pageFilter`，SQL 以 `author_id IN (SELECT following_id FROM user_follow WHERE follower_id = ?)` 过滤，关键词、标签、排序照常生效。该接口是公开读取接口，未登录时由 `requireId` 抛出 401。

### 评论 @ 提及

- 解析规则在 `utils/Mentions`：`@` 后接 3–20 位字母、数字、下划线，且 `@` 前后不能紧挨字母数字（避免把邮箱当作提及），每条评论最多取 10 个。前端 `utils/mention.js` 使用同样的正则做渲染切分。
- `ArticleCommentServiceImpl.attachMentions` 对一批评论只查一次库（`UserMapper.findMentionableByUsernames`，只返回未注销用户），填充 `ArticleComment.mentions`。发表评论时给被提及者发 `mention` 通知，已经因 `comment` / `reply` 收到通知的人不重复发；编辑评论不补发。
- 评论和文章都返回了 `username` / `authorUsername`，前端评论区用它们组成输入 `@` 时的候选。

### 搜索

关键词按子串匹配标题、正文和作者昵称。`ArticleServiceImpl` 生成两个参数：

- `likeKeyword`：转义了 `%`、`_`、`\` 的关键词，保证按字面匹配；
- `fulltextKeyword`：把关键词按非字母数字字符拆成片段，生成 `+"片段1" +"片段2"`，先用全文索引缩小候选范围，再用 `LIKE` 精确判断。ngram 会忽略标点，单靠 `MATCH` 会把 “100%” 当成 “100”。任一片段不足 2 个字符（ngram 的最小单位）时为 `null`，只用 `LIKE`。

### 通知

`NotificationService.notify` / `retract` 由评论、点赞、关注、@ 提及的业务代码调用，自动忽略对自己内容的操作。AI 账号写了草稿时，通知它的主人（`ai_draft`）。取消点赞或关注时撤回对应通知；删除评论、文章、账号时同步删除相关通知（见 `ArticleCommentServiceImpl.deleteComment`、`ArticleMapper.deleteNotificationsByArticleId`、`UserServiceImpl.deleteAccount`）。前端每 60 秒轮询一次未读数。

### 图片

- `UploadStorage` 根据文件头识别图片类型，忽略客户端上报的 Content-Type 和文件名，不接受 SVG；限制 5 MB 和 4000 万像素，去掉照片里的位置和设备信息。
- 上传后生成 480 和 1200 像素宽的小图，存在上传目录的 `480/`、`1200/` 下，文件名相同；原图更小或是动图时不生成。前端用 `thumbUrl(url, 480)` 取小图。
- `UploadCleanupService` 每天 3:30（`app.upload.cleanup-cron`）删除不再被头像、文章（含草稿）或站点外观引用、且上传超过 24 小时的文件，小图一起删除。只处理上传接口生成的 UUID 文件名。

### 已注销用户

账号是软删除（`user.is_deleted`）。文章、评论、通知的查询在 SQL 中把已注销用户的昵称替换为“已注销用户”、头像置空，并返回 `authorDeleted` / `userDeleted` / `actorDeleted` 供前端去掉主页链接。

### 认证

- 登录成功后返回 JWT，前端将其**原样**放入 `Authorization` 请求头，不加 `Bearer` 前缀。
- 有效期默认 30 天。token 用了一天以后，`LoginInterceptor` 会在 `X-Renewed-Token` 响应头里给一个新的，前端 `request.js` 自动换上。
- `LoginInterceptor` 拦截除 `WebConfig` 中排除路径以外的所有请求，解析出的 claims 存入 `ThreadLocalUtil`，请求结束时清理。业务代码从 `ThreadLocalUtil.get()` 获取当前用户。
- JWT 中带有签发时间 `issuedAt`（秒）。拦截器每次都会通过 `UserMapper.isTokenActive` 查库确认：账号未注销、未停用，且 `password_updated_time` 不晚于签发时间。所以改密码、停用和注销会立即让旧 token 失效。签发 token 统一走 `UserController.issueToken`。
- 登录失败锁定（`LoginAttemptService`）和各种频率限制（`RateLimiter`，规则都写在它的 `Rule` 里）的计数保存在内存中：重启后清空，多实例部署时需要换成 Redis。两者通过注入 `Clock` 来测试时间相关逻辑（见测试中的 `MutableClock`）。
- 登录限制按 `request.getRemoteAddr()` 统计 IP。`server.forward-headers-strategy: native` 让部署在本机反向代理之后时也能拿到真实 IP。
- 部分 GET 接口（文章列表、文章详情、评论列表、用户主页等）为公开读取：不要求登录，但若携带有效 JWT 会解析当前用户，用于计算 `likedByMe` 等字段。

### 站长、AI 账号和密钥

- 站长由 `BLOG_ADMIN_USERNAMES` 指定，数据库里没有角色字段，因此拿到数据库写权限也不能直接变成站长。`AdminInterceptor` 保护 `/admin/**`，service 里用 `AdminPolicy.isCurrentAdmin()` 判断。
- AI 账号是 `account_type = 'ai'` 的普通用户，`owner_id` 指向主人。只有它们能有密钥。
- 密钥以 `yxx_` 开头，数据库只存 SHA-256。验证后和登录 token 一样把用户放进 `ThreadLocalUtil`，另外带上权限。能访问哪些普通接口由 `ApiKeyRules` 的白名单决定；发布、删除等与内容有关的权限在 service 里用 `CurrentUser.requireScope` 检查，网页登录的用户不受限。
- 管理操作和通过密钥做的修改用 `AuditService` 写入 `audit_log`。
- MCP 使用 Spring AI 的无状态 Streamable HTTP。工具在处理请求的线程里执行，所以 `CurrentUser` 可以直接用。

### 分享预览

`web/index.html` 里 `<!--share:start-->` 和 `<!--share:end-->` 之间的内容，由 `SharePageService` 换成文章的标题、摘要和封面图。线上 Nginx 把 `/articles/{id}` 转给后端的 `/pages/articles/{id}`，后端出错时退回静态的 `index.html`。

### 响应与错误

- 所有接口返回 `ApiResponse`：`{ success, message, data }`，分页数据使用 `PageResult`。
- 可预期的失败抛出 `BusinessException` 并指定 HTTP 状态码（400 / 401 / 403 / 404 / 409 / 429），由 `GlobalExceptionHandler` 统一转换；参数校验失败返回 400，未处理异常返回 500。

## 前端架构

| 位置 | 职责 |
| --- | --- |
| `src/api/index.js` | 所有接口调用，页面里不直接写网址 |
| `src/utils/request.js` | 统一 Axios 实例：自动附带 token、自动换上延期后的 token、全局错误提示（请求加 `silent: true` 则不提示）；收到 401 时清除登录态并派发 `yukiss:auth-expired` 事件 |
| `src/router/index.js` | 路由表；`meta.requiresAuth` 的页面在未登录时跳转到 `/?login=1&redirect=...`；旧地址跳转也在这里 |
| `src/styles/tokens.css` | 全站唯一的颜色、字号、圆角来源，白天和夜里各一套。换配色只改这里 |
| `src/styles/base.css`、`prose.css` | 通用元素、正文排版 |
| `src/components/ui/` | 自建的基础组件。对话框和菜单基于 [Reka UI](https://reka-ui.com/)；提示用 `toast.success()`，确认用 `await confirm({ title, text, action })` |
| `src/composables/useUser.js` | 模块级单例：token、当前用户、是否站长、登录框 |
| `src/composables/useSite.js` | 模块级单例：站长设置的封面、一句话介绍等 |
| `src/composables/useTheme.js`、`useSnow.js` | 白天 / 夜里 / 跟随系统；飘雪开关 |
| `src/composables/useAsync.js` | 加载数据的通用状态：`data`、`error`、`loading`、`reload` |
| `src/composables/useEditor.js` | 编辑器的保存逻辑：本地自动保存、草稿存到服务器、恢复、冲突处理 |
| `src/composables/useNotifications.js` | 模块级单例的未读通知数，登录后每 60 秒轮询一次 |
| `src/utils/markdown.js` + `components/MarkdownContent.vue` | Markdown 渲染，输出经 DOMPurify 过滤；这是唯一允许 `v-html` 的地方。图片只允许外部 http(s) 地址和本站 `/uploads/` |
| `src/utils/media.js` | 补全上传图片的地址、取小图 |
| `src/views/`、`src/views/admin/` | 页面、管理后台的各个分区 |
| `src/tools/` | 小工具 |

### 编辑器怎么保存

- 停下 1 秒后存到浏览器（`utils/localDraft.js`）；停下 5 秒后，草稿再存到服务器。已发布的文章不会自动更新，要点“保存修改”。
- 重新打开时，如果本地有没保存到服务器的内容，会恢复并提示。
- 第一次存草稿后地址从 `/editor` 变成 `/editor/{id}`，两者是同一条路由，页面不会重新加载。

### 增加一个小工具

在 `src/tools/` 下建文件夹，写好 `index.vue`，然后在 `src/tools/registry.js` 登记一行，列表页和地址 `/tools/<name>` 会自动出现。工具应当完全在浏览器里运行，不上传用户的文件；代码按工具分开加载，不影响首页。

### 首页体积

首页首次加载的 JS 和 CSS 压缩后控制在 120 KB 以内。正文渲染、编辑器、后台等都是用到时才加载，新增依赖前先看 `npm run build` 的输出。

## 约定

- 新增或修改接口时，同步更新 [API.md](API.md)。
- 界面文案与接口错误信息使用中文，直接说清楚发生了什么、怎么办。
- 后端读取当前用户统一用 `CurrentUser.idOrNull()` / `CurrentUser.requireId()`。
- 前端请求统一写在 `src/api/index.js`，不要直接创建新的 Axios 实例。
- 线上的 CSP 只允许本站脚本，不要引入外部脚本或内联脚本。
- 前端代码风格由 ESLint（`eslint.config.js`）和 Prettier（`.prettierrc.json`）约束，提交前运行 `npm run lint` 和 `npm run format`。
- 前端测试与源文件放在同一目录，命名为 `*.test.js`。

## 测试

```bash
cd server
mvn test                                     # 全部
mvn test -Dtest=ArticleServiceImplTest       # 单个测试类
mvn test -Dtest=ArticleServiceImplTest#方法名  # 单个测试方法
```

```bash
cd web
npm test                                     # 全部单元测试
npx vitest run src/utils/markdown.test.js    # 单个文件
npm run lint                                 # ESLint
npm run format                               # Prettier 格式化（format:check 只检查）
```

Node 25 及以上运行 `npm test` 时要加 `NODE_OPTIONS=--no-experimental-webstorage`，否则 Node 自带的 `localStorage` 会盖住 jsdom 的。

### 后端

- 单元测试直接构造 `*ServiceImpl`，用 Mockito 模拟 mapper，通过 `ThreadLocalUtil.set(...)` 设置当前用户（在 `@AfterEach` 中清理）。`ApiWebLayerTest` 用 MockMvc 加上真实的拦截器和全局异常处理，覆盖鉴权和状态码。
- `integration/` 下的测试启动完整的后端，连真实的 MySQL 走 HTTP，覆盖迁移、文章、账号、后台和 MCP。设置了 `BLOG_TEST_DB_URL` 才会运行，否则跳过：

```bash
mysql -uroot -p -e "CREATE DATABASE blog_test"
BLOG_TEST_DB_URL="jdbc:mysql://localhost:3306/blog_test?serverTimezone=GMT%2B8" \
BLOG_TEST_DB_USERNAME=root BLOG_TEST_DB_PASSWORD=你的密码 mvn test
```

**这些测试会清空那个库里的所有表**，只能用专门的空库。

### 端到端

`web/e2e/` 用 Playwright 打开真实的浏览器，操作正式构建的页面、真实的后端和 MySQL，覆盖阅读、写作、评论、管理和无障碍检查，跑电脑 / 手机、白天 / 夜里四种组合。页面的转发规则和安全限制与线上 Nginx 一致（见 `vite.config.js`）。

```bash
(cd server && mvn -DskipTests package) && cd web && npm run build
npx playwright install --only-shell chromium   # 只需一次
E2E_DB_URL="jdbc:mysql://localhost:3306/blog_test?serverTimezone=GMT%2B8" E2E_DB_PASSWORD=你的密码 npm run test:e2e
```

第一次运行需要空库，会自动创建测试账号和文章。

### 持续集成

`.github/workflows/ci.yml` 只手动运行（Actions → CI → Run workflow，或 `gh workflow run CI --ref 分支名`），推送和 Pull Request 不会触发，所以提交前请先在本机跑测试。内容：

- 后端：单元测试和 MySQL 8.0 集成测试
- 前端：lint、格式检查、单元测试和构建
- 端到端：Playwright；检查部署脚本；用真实的 Nginx 检查 `deploy/nginx/yuexiaxue.conf` 的转发、缓存和响应头（`deploy/test-nginx.sh`）

## 构建与发布

前端：

```bash
cd web
npm run build      # 产物输出到 web/dist，后端地址取自 .env.production（/api）
```

生产环境由 Nginx 托管 `web/dist`，并把 `/api/` 反向代理到后端，详见 [DEPLOYMENT.md](DEPLOYMENT.md)。部署只需在本机执行 `bash deploy/deploy.sh`。

后端：

```bash
cd server
mvn clean package  # 产物为 target/blog-backend.jar
java -jar target/blog-backend.jar
```
