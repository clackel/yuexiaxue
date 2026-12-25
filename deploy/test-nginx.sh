#!/usr/bin/env bash
# 用真实的 Nginx 检查 deploy/nginx/yuexiaxue.conf，只在 CI 的一次性机器上运行（会改 /etc 和 /var/www）。
# 运行前：web/dist 已构建；后端在 4000 端口运行，BLOG_WEB_INDEX 指向 /var/www/yuexiaxue/index.html；库里至少有一篇公开文章。
# 用法：sudo bash deploy/test-nginx.sh <后端进程号>
set -euo pipefail

BACKEND_PID="${1:?用法: test-nginx.sh <后端进程号>}"
[[ ${CI:-} == true ]] || { echo "只能在 CI 里运行" >&2; exit 1; }
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DOMAIN=blog.yukixs.space
CERT=/etc/letsencrypt/live/$DOMAIN
SITE="https://$DOMAIN"

mkdir -p "$CERT" /var/www/yuexiaxue
openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj "/CN=$DOMAIN" \
    -keyout "$CERT/privkey.pem" -out "$CERT/fullchain.pem" 2>/dev/null
cp -r "$ROOT/web/dist/." /var/www/yuexiaxue/
cp "$ROOT/deploy/nginx/yuexiaxue.conf" /etc/nginx/sites-available/yuexiaxue
ln -sf /etc/nginx/sites-available/yuexiaxue /etc/nginx/sites-enabled/yuexiaxue
nginx -t
nginx -s reload 2>/dev/null || nginx

failed=0
get() { curl -sk --resolve "$DOMAIN:443:127.0.0.1" "$@"; }
# 用法：expect <说明> <实际内容> <应包含的文字>
expect() {
    if grep -qiF -- "$3" <<<"$2"; then echo "ok   $1"; else
        echo "FAIL $1：没有找到 $3" >&2
        head -c 600 <<<"$2" >&2
        failed=1
    fi
}
status() { get -o /dev/null -w '%{http_code}' "$@"; }

ID=$(get "$SITE/api/articles/page" | grep -oE '"id":[0-9]+' | head -n 1 | cut -d : -f 2)
ASSET=$(grep -oE '/assets/[^"]+\.js' "$ROOT/web/dist/index.html" | head -n 1)

expect "首页响应头 CSP" "$(get -i "$SITE/")" "content-security-policy: default-src 'self'"
expect "首页响应头 HSTS" "$(get -i "$SITE/")" 'strict-transport-security:'
expect "首页不长期缓存" "$(get -i "$SITE/")" 'cache-control: no-cache'
expect "构建产物长期缓存" "$(get -i "$SITE$ASSET")" 'immutable'
expect "不存在的构建产物" "$(status "$SITE/assets/none.js")" 404
expect "接口转发" "$(get "$SITE/api/articles/tags")" '"success":true'
expect "接口也有安全头" "$(get -i "$SITE/api/articles/tags")" 'x-content-type-options: nosniff'
expect "文章页写入分享信息" "$(get "$SITE/articles/$ID")" 'property="og:type" content="article"'
expect "文章页能加载前端" "$(get "$SITE/articles/$ID")" "$ASSET"
expect "不存在的文章" "$(status "$SITE/articles/99999999")" 404
expect "其他前端路由" "$(status "$SITE/gallery")" 200
expect "RSS" "$(get "$SITE/feed.xml")" '<rss'
expect "站点地图" "$(get "$SITE/sitemap.xml")" "$SITE/articles/$ID"
expect "robots" "$(get "$SITE/robots.txt")" 'sitemap.xml'
expect "MCP 需要密钥" "$(status -X POST "$SITE/mcp")" 401
expect "超过上限的上传" "$(head -c 13000000 /dev/zero | status -X POST --data-binary @- "$SITE/api/upload")" 413

kill "$BACKEND_PID"
for _ in $(seq 1 20); do curl -s -o /dev/null http://127.0.0.1:4000/ || break; sleep 1; done
expect "后端停止时文章页退回普通页面" "$(status "$SITE/articles/$ID")" 200
expect "后端停止时接口返回 502" "$(status "$SITE/api/articles/tags")" 502
exit $failed
