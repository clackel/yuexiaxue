# 月下雪

写文章、放画的个人博客：<https://blog.yukixs.space>。界面白天是雪地，夜里是月夜。前后端分离，支持多个账号和评论，也可以通过 MCP 让 AI 帮忙写草稿。

## 功能

- 阅读：文章、画廊（所有文章里的图）、按月归档、标签、全文搜索、RSS；分享文章时带标题、摘要和封面
- 写作：Markdown 编辑器，自动保存，粘贴或拖拽传图，边写边预览；草稿、标签、封面和摘要
- 互动：评论与回复、`@` 提及、喜欢、收藏、关注和站内通知
- 小工具：图片压缩、图片取色、月相日历、专注计时、倒数日、节拍测速，全部在浏览器里运行
- 管理：邀请码注册、停用账号、重置密码、更换封面和插图、操作记录
- AI 接入：每个 AI 一个账号和一把密钥，权限逐项可选，默认只能写草稿，见 [MCP 文档](docs/MCP.md)
- 安全：改密码后旧登录立即失效、登录锁定和频率限制、按文件内容校验图片、去掉照片里的位置信息、CSP
- 运维：一键部署、每日备份、一键回滚

## 技术栈

| 部分 | 技术 |
| --- | --- |
| 前端 `web/` | Vue 3、Vite、Vue Router、Reka UI、Axios、markdown-it、DOMPurify |
| 后端 `server/` | Java 21、Spring Boot 4、MyBatis、MySQL、Flyway、Spring AI（MCP）、java-jwt、Lombok |
| 测试 | JUnit 5、Mockito、Vitest、Vue Test Utils、Playwright |

## 目录结构

```text
yuexiaxue/
├── server/        Spring Boot 后端（端口 4000）
├── web/           Vue 3 前端（端口 3000）
├── docs/          项目文档
│   ├── API.md         接口文档
│   ├── MCP.md         让 AI 使用博客
│   ├── DEVELOPMENT.md 开发指南（配置、架构、约定、测试）
│   └── DEPLOYMENT.md  部署指南（服务器初始化、一键部署、运维）
├── deploy/        Nginx / systemd 配置、部署脚本和维护命令
├── uploads/       上传文件目录（运行时生成，已忽略）
└── start.bat      Windows 一键启动脚本
```

## 快速开始

### 环境要求

- JDK 21
- Maven 3.9+
- Node.js 22+ 与 npm
- MySQL 8（数据库 `my_blog_db` 与表结构会在后端启动时自动创建）

### 配置

后端配置通过 `BLOG_*` 变量覆盖。复制 `server/.env.example` 为 `server/.env`，至少填写数据库密码 `BLOG_DB_PASSWORD` 和你的用户名 `BLOG_ADMIN_USERNAMES`：

```bash
cp server/.env.example server/.env
```

后端启动时会自动读取 `server/.env`（需在 `server/` 目录下启动）。同名的系统环境变量优先级更高。`.env` 已被 git 忽略，不要提交。

前端如需修改后端地址，复制 `web/.env.example` 为 `web/.env` 并修改 `VITE_API_BASE_URL`（默认 `http://localhost:4000`）。

### 启动

Windows 下可直接运行根目录的 `start.bat`，它会检查依赖、首次安装前端依赖，并在两个窗口中分别启动前后端。

也可以手动启动：

```bash
cd server
mvn spring-boot:run
```

```bash
cd web
npm install
npm run dev
```

启动后访问 <http://127.0.0.1:3000>，用 `BLOG_ADMIN_USERNAMES` 里的用户名注册。第一个账号不需要邀请码，之后的在“管理 → 邀请码”里生成。

## 测试

```bash
cd server
mvn test
```

```bash
cd web
npm test
npm run lint
```

GitHub Actions 里的 CI 包含前后端测试、真实数据库和浏览器的端到端测试，需要时手动运行（Actions → CI → Run workflow），推送时不会自动运行。连数据库的测试怎么在本机运行，见[开发指南](docs/DEVELOPMENT.md#测试)。

## 文档

- [接口文档](docs/API.md)：请求约定、数据结构与全部接口
- [开发指南](docs/DEVELOPMENT.md)：配置项、架构说明、编码约定与构建发布
- [让 AI 使用博客](docs/MCP.md)：账号、密钥、各程序的接入方法和全部工具
- [部署指南](docs/DEPLOYMENT.md)：服务器初始化、`bash deploy/deploy.sh` 一键部署、日志、回滚与备份
