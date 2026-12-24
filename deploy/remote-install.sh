#!/usr/bin/env bash
# 在服务器上以 root 执行，由 deploy/deploy.sh 调用，不需要手动运行。
# 把上传到暂存目录的构建产物安装到位，更新 Nginx / systemd 配置，重启后端并做健康检查。
# 上一个版本保留为 app.jar.prev 和 /var/www/yuexiaxue.prev，用于回滚。
set -euo pipefail

STAGE="${1:?用法: remote-install.sh <暂存目录>}"
APP_DIR=/opt/yuexiaxue
WEB_DIR=/var/www/yuexiaxue
SERVICE=yuexiaxue
DOMAIN=blog.yukixs.space
SITE=/etc/nginx/sites-available/yuexiaxue
LINK=/etc/nginx/sites-enabled/yuexiaxue

if [[ ! -f /etc/yuexiaxue/blog.env ]]; then
    echo "缺少 /etc/yuexiaxue/blog.env，请先运行 deploy/setup-server.sh" >&2
    exit 1
fi
if [[ ! -f /etc/letsencrypt/live/$DOMAIN/fullchain.pem ]]; then
    echo "缺少 $DOMAIN 的证书，请先运行 deploy/setup-https.sh" >&2
    exit 1
fi

# 最先检查 Nginx 配置：服务器上还有其他站点，检查不通过时必须恢复原状，否则会影响它们重载
echo "==> 更新 Nginx 配置"
[[ -f $SITE ]] && cp -p "$SITE" "$STAGE/nginx.old"
WAS_ENABLED=$([[ -e $LINK ]] && echo 1 || echo 0)
install -m 644 "$STAGE/yuexiaxue.conf" "$SITE"
ln -sf "$SITE" "$LINK"
if ! nginx -t -q; then
    if [[ -f $STAGE/nginx.old ]]; then cp -p "$STAGE/nginx.old" "$SITE"; else rm -f "$SITE"; fi
    [[ $WAS_ENABLED == 1 ]] || rm -f "$LINK"
    echo "!! Nginx 配置检查失败，已恢复原配置，未部署" >&2
    exit 1
fi

echo "==> 安装前端"
rm -rf "${WEB_DIR}.new"
cp -r "$STAGE/web" "${WEB_DIR}.new"
chown -R root:root "${WEB_DIR}.new"
chmod -R u=rwX,go=rX "${WEB_DIR}.new"
rm -rf "${WEB_DIR}.prev"
[[ -d $WEB_DIR ]] && mv "$WEB_DIR" "${WEB_DIR}.prev"
mv "${WEB_DIR}.new" "$WEB_DIR"

echo "==> 安装后端"
[[ -f $APP_DIR/app.jar ]] && cp -p "$APP_DIR/app.jar" "$APP_DIR/app.jar.prev"
install -o yukiss -g yukiss -m 640 "$STAGE/app.jar" "$APP_DIR/app.jar"

echo "==> 更新 systemd 配置，重载 Nginx"
install -m 644 "$STAGE/yuexiaxue.service" /etc/systemd/system/$SERVICE.service
systemctl daemon-reload
systemctl enable $SERVICE >/dev/null 2>&1
systemctl reload nginx

echo "==> 重启后端"
systemctl restart $SERVICE

# 公开接口 /articles/tags 能返回数据即视为启动成功（启动时会先执行表结构升级）
echo -n "==> 等待后端就绪"
for _ in $(seq 1 60); do
    if curl -fs -o /dev/null http://127.0.0.1:4000/articles/tags; then
        echo " OK"
        curl -fsS -o /dev/null --resolve "$DOMAIN:443:127.0.0.1" "https://$DOMAIN/api/articles/tags" && echo "==> Nginx /api 转发正常"
        rm -rf "$STAGE"
        exit 0
    fi
    if ! systemctl is-active --quiet $SERVICE && [[ $(systemctl show -p NRestarts --value $SERVICE) -ge 3 ]]; then
        break
    fi
    echo -n "."
    sleep 2
done

echo
echo "!! 后端没有在预期时间内就绪，最近日志：" >&2
journalctl -u $SERVICE -n 40 --no-pager >&2 || true
echo "!! 回滚：sudo cp $APP_DIR/app.jar.prev $APP_DIR/app.jar && sudo systemctl restart $SERVICE" >&2
exit 1
