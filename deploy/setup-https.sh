#!/usr/bin/env bash
# 为博客域名申请 Let's Encrypt 证书并设置自动续期，每台服务器运行一次，可重复执行。
# 使用独立的 certbot（Python venv）和独立的定时器，只管理本域名的证书，不影响服务器上的其他证书。
# 不要改用 apt 安装 certbot：它自带的定时器会续期服务器上的所有证书。
#
# 前提：域名已解析到这台服务器，80 端口已放通。
# 用法（在本机仓库根目录）：
#   ssh Acana 'sudo bash -s' < deploy/setup-https.sh
set -euo pipefail

DOMAIN=blog.yukixs.space
SITE=/etc/nginx/sites-available/yuexiaxue
LINK=/etc/nginx/sites-enabled/yuexiaxue
WEBROOT=/var/www/yuexiaxue-acme
VENV=/opt/yuexiaxue-acme/venv
CERT=/etc/letsencrypt/live/$DOMAIN/fullchain.pem

if [[ $EUID -ne 0 ]]; then
    echo "请用 sudo 运行" >&2
    exit 1
fi

if [[ ! -x $VENV/bin/certbot ]]; then
    echo "==> 安装 certbot"
    export DEBIAN_FRONTEND=noninteractive
    python3 -c 'import ensurepip' 2>/dev/null || apt-get install -y -qq python3-venv >/dev/null
    python3 -m venv "$VENV"
    "$VENV/bin/pip" install -q --disable-pip-version-check certbot
fi
install -d -m 755 "$WEBROOT"

if [[ ! -f $CERT ]]; then
    # 证书还不存在时，正式配置无法通过 nginx -t，先用只响应验证请求的临时站点
    echo "==> 申请证书：$DOMAIN"
    cat >"$SITE" <<CONF
server {
    listen 80;
    listen [::]:80;
    server_name $DOMAIN;
    location ^~ /.well-known/acme-challenge/ {
        root $WEBROOT;
        default_type text/plain;
    }
    location / { return 503; }
}
CONF
    ln -sf "$SITE" "$LINK"
    if ! nginx -t -q; then
        rm -f "$LINK"
        echo "!! Nginx 配置检查失败，已停用临时站点" >&2
        exit 1
    fi
    systemctl reload nginx
    "$VENV/bin/certbot" certonly --webroot -w "$WEBROOT" -d "$DOMAIN" --cert-name "$DOMAIN" \
        --non-interactive --agree-tos --register-unsafely-without-email
fi

echo "==> 设置自动续期"
cat >/etc/systemd/system/yuexiaxue-cert-renew.service <<UNIT
[Unit]
Description=Renew HTTPS certificate for $DOMAIN
After=network-online.target nginx.service
Wants=network-online.target

[Service]
Type=oneshot
ExecStart=$VENV/bin/certbot renew --cert-name $DOMAIN --non-interactive --quiet --deploy-hook "/usr/sbin/nginx -t && /usr/bin/systemctl reload nginx"
UNIT
cat >/etc/systemd/system/yuexiaxue-cert-renew.timer <<UNIT
[Unit]
Description=Check the $DOMAIN certificate twice a day

[Timer]
OnCalendar=*-*-* 04,16:30:00
RandomizedDelaySec=20m
Persistent=true

[Install]
WantedBy=timers.target
UNIT
systemctl daemon-reload
systemctl enable --now yuexiaxue-cert-renew.timer >/dev/null 2>&1

echo "==> 完成"
openssl x509 -noout -subject -enddate -in "$CERT"
