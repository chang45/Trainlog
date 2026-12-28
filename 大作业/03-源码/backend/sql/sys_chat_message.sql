-- ==========================================================
-- 聊天消息表
-- 单聊：from_user_id 发送者，to_user_id 接收者
-- ==========================================================

CREATE TABLE IF NOT EXISTS sys_chat_message (
    id           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    from_user_id BIGINT      NOT NULL COMMENT '发送者ID',
    client_message_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
    to_user_id   BIGINT      NOT NULL COMMENT '接收者ID',
    content      TEXT        NOT NULL COMMENT '消息内容',
    type         VARCHAR(20) NOT NULL DEFAULT 'TEXT' COMMENT '消息类型：TEXT文本 / IMAGE图片',
    is_read      TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '接收者是否已读：0未读 1已读',
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
    PRIMARY KEY (id),
    KEY idx_chat_from (from_user_id),
    KEY idx_chat_to (to_user_id),
    UNIQUE KEY uk_chat_client_id (from_user_id, client_message_id),
    KEY idx_chat_read_cursor (to_user_id, from_user_id, is_read, id),
    KEY idx_chat_pair (from_user_id, to_user_id, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '聊天消息';
