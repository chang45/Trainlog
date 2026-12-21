-- ==========================================================
-- 好友关系表
-- 一条记录代表一次好友申请：user_id 申请人，friend_id 被申请人
-- ==========================================================

CREATE TABLE IF NOT EXISTS sys_user_friend (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT      NOT NULL COMMENT '申请人ID',
    friend_id  BIGINT      NOT NULL COMMENT '被申请人ID',
    status     VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待处理 / ACCEPTED已通过 / REJECTED已拒绝',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    pair_low BIGINT GENERATED ALWAYS AS (LEAST(user_id, friend_id)) STORED,
    pair_high BIGINT GENERATED ALWAYS AS (GREATEST(user_id, friend_id)) STORED,
    UNIQUE KEY uk_friend_pair (user_id, friend_id),
    UNIQUE KEY uk_friend_unordered (pair_low, pair_high),
    KEY idx_friend_user (user_id),
    KEY idx_friend_target (friend_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '好友关系';
