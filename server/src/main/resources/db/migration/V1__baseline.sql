-- 初始表结构，与引入 Flyway 之前的线上库一致。
-- 已有的库会被直接标记为 V1（spring.flyway.baseline-on-migrate），不会执行这个文件。

-- ngram 会丢弃包含停用词的词元（默认停用词表里有 a、i 等单字母），
-- 建全文索引时在同一连接上临时关闭，否则大部分英文无法被检索。
SET SESSION innodb_ft_enable_stopword = OFF;

CREATE TABLE article (
  id int NOT NULL AUTO_INCREMENT,
  author_id int NOT NULL,
  title varchar(80) NOT NULL,
  content mediumtext NOT NULL,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  status varchar(20) NOT NULL DEFAULT 'published',
  like_count int NOT NULL DEFAULT 0,
  comment_count int NOT NULL DEFAULT 0,
  last_comment_time datetime DEFAULT NULL,
  bookmark_count int NOT NULL DEFAULT 0,
  view_count int NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_article_author (author_id),
  KEY idx_article_created (create_time),
  KEY idx_article_status_created (status,create_time),
  FULLTEXT KEY ft_article_title_content (title,content) WITH PARSER ngram
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE article_bookmark (
  id int NOT NULL AUTO_INCREMENT,
  user_id int NOT NULL,
  article_id int NOT NULL,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_article_bookmark_user_article (user_id,article_id),
  KEY idx_article_bookmark_article (article_id),
  KEY idx_article_bookmark_user_time (user_id,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE article_comment (
  id int NOT NULL AUTO_INCREMENT,
  content varchar(500) NOT NULL,
  article_id int NOT NULL,
  user_id int NOT NULL,
  parent_id int DEFAULT NULL,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time datetime DEFAULT NULL,
  PRIMARY KEY (id),
  KEY idx_article_comment_article (article_id),
  KEY idx_article_comment_parent (parent_id),
  KEY idx_article_comment_article_time (article_id,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE article_like (
  id int NOT NULL AUTO_INCREMENT,
  user_id int NOT NULL,
  article_id int NOT NULL,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_article_like_user_article (user_id,article_id),
  KEY idx_article_like_article (article_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE article_tag (
  id int NOT NULL AUTO_INCREMENT,
  article_id int NOT NULL,
  name varchar(20) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_article_tag_article_name (article_id,name),
  KEY idx_article_tag_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE comment_like (
  id int NOT NULL AUTO_INCREMENT,
  user_id int NOT NULL,
  comment_id int NOT NULL,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_comment_like_user_comment (user_id,comment_id),
  KEY idx_comment_like_comment (comment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE notification (
  id int NOT NULL AUTO_INCREMENT,
  user_id int NOT NULL,
  actor_id int NOT NULL,
  type varchar(30) NOT NULL,
  article_id int DEFAULT NULL,
  comment_id int DEFAULT NULL,
  is_read tinyint(1) NOT NULL DEFAULT 0,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_notification_user_time (user_id,create_time),
  KEY idx_notification_user_read (user_id,is_read),
  KEY idx_notification_article (article_id),
  KEY idx_notification_comment (comment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user (
  id int NOT NULL AUTO_INCREMENT,
  username varchar(20) NOT NULL,
  password varchar(255) NOT NULL,
  nickname varchar(30) DEFAULT NULL,
  email varchar(120) DEFAULT NULL,
  email_verified tinyint(1) NOT NULL DEFAULT 0,
  avatar varchar(255) DEFAULT NULL,
  bio varchar(300) DEFAULT NULL,
  gender varchar(20) DEFAULT NULL,
  birthday date DEFAULT NULL,
  location varchar(80) DEFAULT NULL,
  website varchar(180) DEFAULT NULL,
  role varchar(20) NOT NULL DEFAULT 'USER',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_login_time datetime DEFAULT NULL,
  password_updated_time datetime DEFAULT NULL,
  deleted_time datetime DEFAULT NULL,
  is_deleted tinyint(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username),
  UNIQUE KEY uk_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE user_follow (
  id int NOT NULL AUTO_INCREMENT,
  follower_id int NOT NULL,
  following_id int NOT NULL,
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_follow_relation (follower_id,following_id),
  KEY idx_user_follow_follower (follower_id),
  KEY idx_user_follow_following (following_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET SESSION innodb_ft_enable_stopword = ON;
