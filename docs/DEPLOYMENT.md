# 部署指南

本文档说明如何把月下雪部署到一台 Ubuntu 24.04 服务器（当前为腾讯云轻量应用服务器）。部署相关文件都在 `deploy/` 目录。

站点地址：<https://blog.yukixs.space>。这台服务器上还运行着其他服务，它们共用 Nginx 的 80 / 443 端口，修改 Nginx 或证书前请先看[与其他服务共用服务器](#与其他服务共用服务器)。

## 架构

```text
浏览器 ──HTTPS──▶ Nginx :443（server_name blog.yukixs.space；:80 只跳转到 HTTPS）
                  ├── /articles/12              → 后端，写好分享信息的网页；后端出错时退回 index.html
                  ├── /feed.xml、/sitemap.xml、/robots.txt、/mcp → 后端
                  ├── /api/                     → 127.0.0.1:4000（Spring Boot，去掉 /api 前缀后转发）
                  │                                └── MySQL 8（只监听 127.0.0.1:3306）
                  └── 其余                      → /var/www/yuexiaxue（前端静态文件，路由回退到 index.html）
```

- 前端和后端同域，生产构建时 `VITE_API_BASE_URL=/api`（见 `web/.env.production`），不存在跨域问题。
- 上传文件保存在 `/var/lib/yuexiaxue/uploads`，通过 `/api/uploads/文件名` 访问。
- 后端只监听 `127.0.0.1`，不能绕过 Nginx 直接访问。

| 文件 | 服务器上的位置 | 作用 |
| --- | --- | --- |
| `deploy/nginx/yuexiaxue.conf` | `/etc/nginx/sites-available/yuexiaxue` | 域名站点：HTTPS、转发、上传大小上限、缓存、gzip 和安全响应头（CSP、HSTS 等） |
| `deploy/systemd/yuexiaxue.service` | `/etc/systemd/system/yuexiaxue.service` | 以 `yukiss` 用户运行后端，开机自启、崩溃自动重启 |
| `deploy/systemd/yuexiaxue-backup.*` | `/etc/systemd/system/` | 每天 4:20 自动备份 |
| `deploy/yuexiaxue` | `/usr/local/bin/yuexiaxue` | 维护命令：备份、恢复、回滚、重置密码 |
| `deploy/setup-server.sh` | — | 新服务器一次性初始化 |
| `deploy/setup-https.sh` | — | 申请域名证书并设置自动续期，每台服务器运行一次 |
| `deploy/deploy.sh` | — | 本机一键构建并部署 |
| `deploy/remote-install.sh` | — | 由 `deploy.sh` 上传到服务器执行的安装步骤 |
| `deploy/test-nginx.sh` | — | CI 用真实的 Nginx 检查站点配置，不要在服务器上运行 |

## 服务器上的目录

| 路径 | 说明 |
| --- | --- |
| `/opt/yuexiaxue/app.jar` | 后端 jar |
| `/var/www/yuexiaxue` | 前端构建产物 |
| `/opt/yuexiaxue/prev` | 上一个版本：jar、网页、Nginx 和 systemd 配置，用于回滚 |
| `/var/backups/yuexiaxue` | 数据库和图片的备份，只有 root 能读 |
| `/var/lib/yuexiaxue/uploads` | 上传的头像和文章图片，`480/`、`1200/` 是自动生成的小图 |
| `/etc/yuexiaxue/blog.env` | 生产配置（数据库密码、JWT 密钥等），权限 `root:yukiss 640` |
| `/etc/letsencrypt/live/blog.yukixs.space` | HTTPS 证书 |
| `/opt/yuexiaxue-acme/venv`、`/var/www/yuexiaxue-acme` | 博客专用的 certbot 和证书验证目录 |

## 首次部署

### 1. 准备服务器

- 防火墙（腾讯云控制台 → 服务器 → 防火墙）：放通 22、80、443，**不要**放通 3306、4000。
- SSH 密钥登录：在控制台“SSH 密钥”中导入本机公钥并绑定实例（绑定后密码登录自动关闭），然后在本机 `~/.ssh/config` 中添加别名：

```text
Host Acana
    HostName 服务器公网IP
    User ubuntu
    IdentityFile ~/.ssh/你的私钥
    IdentitiesOnly yes
```

### 2. 初始化服务器

在仓库根目录执行，参数是站点地址和站长的用户名：

```bash
ssh Acana 'sudo bash -s https://blog.yukixs.space 站长用户名' < deploy/setup-server.sh
```

脚本会安装 JDK 21、MySQL 8、Nginx，创建 `yukiss` 运行账号、目录、数据库 `my_blog_db` 和只能访问该库的专用账号 `yukiss_blog`，并生成 `/etc/yuexiaxue/blog.env`。数据库密码和 JWT 密钥在服务器上随机生成，不会经过本机。脚本可以重复执行：配置文件已存在时不会改动。

### 3. 配置域名和 HTTPS

服务器位于中国大陆，域名需要先完成 ICP 备案。在域名解析（腾讯云 DNSPod）中添加 A 记录：主机记录 `blog`，记录值为服务器公网 IP。解析生效后执行：

```bash
ssh Acana 'sudo bash -s' < deploy/setup-https.sh
```

脚本会安装独立的 certbot、申请 Let's Encrypt 证书，并创建 `yuexiaxue-cert-renew.timer` 每天检查两次续期。更换域名时，需要同时修改 `deploy/nginx/yuexiaxue.conf`、`deploy/setup-https.sh`、`deploy/remote-install.sh` 中的域名，和 `blog.env` 中的 `BLOG_CORS_ALLOWED_ORIGINS`、`BLOG_SITE_URL`、`BLOG_API_URL`，以及 `web/index.html` 中的默认分享图地址。

### 4. 部署

```bash
bash deploy/deploy.sh
```

脚本依次：构建前端和后端（跳过测试）→ 上传到服务器 `/tmp` → 备份数据库和图片 → 存下正在运行的版本 → 检查新的 Nginx 配置，不通过就恢复原样并中止 → 安装新版本并重启 → 健康检查，最多等 2 分钟。新版本没有正常启动时，自动换回上一个版本。默认部署到 SSH 别名 `Acana`，可用 `DEPLOY_HOST=其他主机 bash deploy/deploy.sh` 覆盖。

首次启动时，后端会自动建表。然后打开网站，用 `setup-server.sh` 里填的站长用户名注册，第一个账号不需要邀请码。

## 日常更新

代码推送并确认 CI 通过后，在本机执行 `bash deploy/deploy.sh` 即可。表结构由后端启动时用 Flyway 自动升级，无需手动改库。

## 运维

```bash
ssh Acana

sudo systemctl status yuexiaxue          # 后端状态
sudo journalctl -u yuexiaxue -f          # 实时日志
sudo journalctl -u yuexiaxue --since "1 hour ago"
sudo systemctl restart yuexiaxue         # 重启后端
sudo nginx -t && sudo systemctl reload nginx
systemctl list-timers 'yuexiaxue-*'      # 自动备份和证书续期的时间
sudo yuexiaxue                           # 列出维护命令
sudoedit /etc/yuexiaxue/blog.env         # 修改配置后需要 restart 后端
```

### 回滚到上一个版本

```bash
sudo yuexiaxue rollback
```

程序、网页、Nginx 和 systemd 配置一起换回上一次部署之前的版本，数据不动。再执行一次就换回来。

### 备份与恢复

每天 4:20 自动备份数据库和图片，保留 14 天；每次部署前也会备份。没有变化的图片在多个备份之间只占一份空间。

```bash
sudo yuexiaxue backup            # 立刻备份一次
sudo yuexiaxue backups           # 列出备份
sudo yuexiaxue verify            # 把最新的备份恢复到临时库检查，不影响线上
sudo yuexiaxue restore <备份名>   # 覆盖线上数据，执行前会再备份一次并要求确认
sudo journalctl -u yuexiaxue-backup --since "2 days ago"
```

备份和网站在同一台服务器上，服务器整个损坏时会一起丢失。建议定期下载一份到别处，或在腾讯云控制台打开系统盘快照。

### 站长忘记密码

其他人忘记密码时，站长在“管理 → 账号”里生成重置链接。站长自己忘记时在服务器上执行：

```bash
sudo yuexiaxue reset-password 站长用户名
```

## 生产配置

`/etc/yuexiaxue/blog.env` 中与开发环境不同的设置：

| 变量 | 生产值 | 说明 |
| --- | --- | --- |
| `BLOG_DB_USERNAME` / `BLOG_DB_PASSWORD` | `yukiss_blog` / 随机 | 专用账号，只有 `my_blog_db` 的权限 |
| `BLOG_JWT_SECRET` | 随机 64 位 | 修改后所有用户需要重新登录 |
| `BLOG_ADMIN_USERNAMES` | 站长的用户名 | 能进管理后台的账号，修改后重启生效 |
| `BLOG_SITE_URL` / `BLOG_API_URL` | `https://blog.yukixs.space` / 同左加 `/api` | 分享信息、RSS 和上传地址里的网址 |
| `BLOG_WEB_INDEX` | `/var/www/yuexiaxue/index.html` | 文章页的模板 |
| `BLOG_UPLOAD_DIR` | `/var/lib/yuexiaxue/uploads` | systemd 只允许后端写这个目录 |
| `BLOG_CORS_ALLOWED_ORIGINS` | `https://blog.yukixs.space` | 同域部署时其实用不到，更换域名后同步修改 |
| `BLOG_LOG_LEVEL` | `info` | 项目包的日志级别 |

## 与其他服务共用服务器

- `deploy/nginx/yuexiaxue.conf` 只处理 `blog.yukixs.space`，不要改成 `default_server` 或 `server_name _`：80 端口的默认站点 `acme-http` 负责 stream-helper 的证书验证。
- 不要删除 `/var/www/yukiss-blog`（博客的旧网页目录）：stream-helper 的证书续期仍通过其中的 `.well-known` 验证。
- 不要用 apt 安装 certbot：它自带的定时器会续期服务器上的所有证书。博客的证书由 `yuexiaxue-cert-renew.timer` 单独续期。
- MySQL 没有单独设置开机自启，由 `yuexiaxue.service` 的 `Requires=mysql.service` 一并启动。

## 已知限制

- 每次部署重启后端时，网站有十几秒不能登录和加载文章。
- 登录失败次数、频率限制和一次性上传地址保存在后端内存中，重启后清空；当前为单实例部署，不受影响。
- 备份没有自动传到其他地方。
