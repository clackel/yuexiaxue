#!/usr/bin/env bash
# 在服务器上以 root 执行，由 deploy/deploy.sh 调用，不需要手动运行。
# 备份数据 -> 存下正在运行的版本 -> 安装新版本并重启 -> 健康检查，不正常时自动换回旧版本。
set -euo pipefail

STAGE="${1:?用法: remote-install.sh <暂存目录>}"
DOMAIN=blog.yukixs.space
ENV_FILE=/etc/yuexiaxue/blog.env

if [[ ! -f $ENV_FILE ]]; then
    echo "缺少 $ENV_FILE，请先运行 deploy/setup-server.sh" >&2
    exit 1
fi
if [[ ! -f /etc/letsencrypt/live/$DOMAIN/fullchain.pem ]]; then
    echo "缺少 $DOMAIN 的证书，请先运行 deploy/setup-https.sh" >&2
    exit 1
fi

echo "==> 安装维护命令和每日备份"
install -m 755 "$STAGE/yuexiaxue" /usr/local/bin/yuexiaxue
install -m 644 "$STAGE/yuexiaxue-backup.service" "$STAGE/yuexiaxue-backup.timer" /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now yuexiaxue-backup.timer >/dev/null 2>&1
# shellcheck source=deploy/yuexiaxue
source /usr/local/bin/yuexiaxue

# 旧服务器的配置缺少后来新增的变量：只补缺，不改已有的值
ensure_env() { grep -q "^$1=" "$ENV_FILE" || echo "$1=$2" >>"$ENV_FILE"; }
[[ -z $(tail -c 1 "$ENV_FILE") ]] || echo >>"$ENV_FILE"
ensure_env BLOG_SITE_URL "https://$DOMAIN"
ensure_env BLOG_API_URL "https://$DOMAIN/api"
ensure_env BLOG_WEB_INDEX "$WEB_DIR/index.html"
ensure_env BLOG_ADMIN_USERNAMES ""
# 登录有效期从 12 小时改为 30 天，只替换旧版安装脚本写入的默认值
sed -i 's/^BLOG_JWT_EXPIRATION_HOURS=12$/BLOG_JWT_EXPIRATION_HOURS=720/' "$ENV_FILE"
[[ -n $(env_value BLOG_ADMIN_USERNAMES) ]] || echo "!! 还没有指定站长：在 $ENV_FILE 里填写 BLOG_ADMIN_USERNAMES 后重启" >&2

FIRST=1
if [[ -f $APP_DIR/app.jar ]]; then
    FIRST=0
    backup before-deploy
    rm -rf "$APP_DIR/prev"
    save_version "$APP_DIR/prev"
    # 旧版部署脚本留下的备份，现在统一放在 prev 目录
    rm -rf "$APP_DIR/app.jar.prev" "$WEB_DIR.prev"
fi

echo "==> 安装新版本并重启"
install_version "$STAGE"
systemctl enable $SERVICE >/dev/null 2>&1
if ! (health); then
    [[ $FIRST == 0 ]] || exit 1
    echo "!! 新版本没有正常启动，换回上一个版本" >&2
    rollback
    exit 1
fi

curl -fsS -o /dev/null --resolve "$DOMAIN:443:127.0.0.1" "https://$DOMAIN/api/articles/tags"
echo "==> Nginx 转发正常"
rm -rf "$STAGE"
