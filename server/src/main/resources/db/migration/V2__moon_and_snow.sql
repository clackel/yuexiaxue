-- 只新增字段和表，不修改旧数据：旧版本程序仍能在这个结构上运行，方便回滚。

-- 文章：作者自己填的摘要和封面（可为空）；自动摘要和阅读时间在保存时计算，
-- auto_excerpt 为 NULL 表示还没算过，由 ArticleSummaryBackfill 在启动时补齐。
ALTER TABLE article
    ADD COLUMN excerpt VARCHAR(200) NULL,
    ADD COLUMN cover VARCHAR(255) NULL,
    ADD COLUMN auto_excerpt VARCHAR(300) NULL,
    ADD COLUMN read_minutes INT NOT NULL DEFAULT 1;

-- 账号：human 或 ai；AI 账号归创建它的管理员所有；disabled_time 不为空表示已停用
ALTER TABLE user
    ADD COLUMN account_type VARCHAR(10) NOT NULL DEFAULT 'human',
    ADD COLUMN owner_id INT NULL,
    ADD COLUMN disabled_time DATETIME NULL,
    ADD KEY idx_user_owner (owner_id);

-- 文章用到的图片。position 0 是封面（可能与正文第一张相同），1 起是正文中的图，按出现顺序
CREATE TABLE article_image (
    id INT NOT NULL AUTO_INCREMENT,
    article_id INT NOT NULL,
    position INT NOT NULL,
    url VARCHAR(500) NOT NULL,
    width INT NULL,
    height INT NULL,
    alt VARCHAR(200) NOT NULL DEFAULT '',
    PRIMARY KEY (id),
    UNIQUE KEY uk_article_image_position (article_id, position)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 站点外观：一句话介绍、封面、插图、是否飘雪
CREATE TABLE site_setting (
    name VARCHAR(50) NOT NULL,
    value VARCHAR(500) NULL,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 注册邀请码，每个只能用一次
CREATE TABLE invite_code (
    id INT NOT NULL AUTO_INCREMENT,
    code VARCHAR(32) NOT NULL,
    note VARCHAR(60) NULL,
    created_by INT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_time DATETIME NULL,
    used_by INT NULL,
    used_time DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_invite_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 一次性重置密码链接，只存令牌的 SHA-256
CREATE TABLE password_reset (
    id INT NOT NULL AUTO_INCREMENT,
    user_id INT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    created_by INT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_time DATETIME NOT NULL,
    used_time DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_password_reset_token (token_hash),
    KEY idx_password_reset_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- AI 账号的接口密钥，只存 SHA-256；key_prefix 用于在后台辨认
CREATE TABLE api_key (
    id INT NOT NULL AUTO_INCREMENT,
    user_id INT NOT NULL,
    name VARCHAR(40) NOT NULL,
    key_prefix VARCHAR(16) NOT NULL,
    key_hash CHAR(64) NOT NULL,
    scopes VARCHAR(200) NOT NULL,
    created_by INT NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_used_time DATETIME NULL,
    revoked_time DATETIME NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_api_key_hash (key_hash),
    KEY idx_api_key_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 管理操作和 AI 的写操作记录
CREATE TABLE audit_log (
    id INT NOT NULL AUTO_INCREMENT,
    actor_id INT NULL,
    api_key_id INT NULL,
    action VARCHAR(40) NOT NULL,
    target_type VARCHAR(20) NULL,
    target_id INT NULL,
    detail VARCHAR(300) NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_audit_log_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
