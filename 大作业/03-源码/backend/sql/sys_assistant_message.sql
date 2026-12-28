-- ==========================================================
-- AI 健身小助手对话表
-- ==========================================================

CREATE TABLE IF NOT EXISTS sys_assistant_message (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id    BIGINT      NOT NULL COMMENT '用户ID',
    role       VARCHAR(20) NOT NULL COMMENT 'USER 用户 / ASSISTANT 助手',
    content    TEXT        NOT NULL COMMENT '消息内容',
    status VARCHAR(20) NOT NULL DEFAULT 'DONE',
    pending_user_id BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN user_id ELSE NULL END) STORED,
    UNIQUE KEY uk_assistant_pending_user (pending_user_id),
    KEY idx_assistant_pending_time (status, created_at),
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    KEY idx_assistant_user (user_id, id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = 'AI 健身小助手对话';
