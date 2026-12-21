-- ==========================================================
-- TrainLog 饮食图片异步识别任务（MySQL 5.7+）
-- ==========================================================

USE trainlog;

CREATE TABLE IF NOT EXISTS diet_recognition_task (
    id            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id       VARCHAR(64) NOT NULL                COMMENT '任务ID（UUID）',
    request_id    CHAR(64) DEFAULT NULL,
    UNIQUE KEY uk_recognition_request (user_id, request_id),
    KEY idx_recognition_user_status (user_id, status),
    user_id       BIGINT      NOT NULL                COMMENT '用户ID',
    meal_type     VARCHAR(16) NOT NULL                COMMENT '餐次',
    status        VARCHAR(16) NOT NULL                COMMENT 'PENDING/QUEUED/PROCESSING/SUCCESS/FAILED',
    record_id     BIGINT      DEFAULT NULL            COMMENT '识别成功后写入的 diet_record.id',
    error_message VARCHAR(500) DEFAULT NULL           COMMENT '失败原因',
    created_at    DATETIME(6) NOT NULL                COMMENT '创建时间',
    updated_at    DATETIME(6) NOT NULL                COMMENT '更新时间',
    eaten_date DATE DEFAULT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    manual_retries INT NOT NULL DEFAULT 0,
    delivery_id VARCHAR(36) DEFAULT NULL,
    next_run_at DATETIME(6) DEFAULT NULL,
    dlq_received_at DATETIME(6) DEFAULT NULL,
    KEY idx_recognition_due (status, next_run_at),
    UNIQUE KEY uk_recognition_delivery (delivery_id),
    KEY idx_recognition_failed (status, updated_at, id),
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_id (task_id),
    KEY idx_task_user (user_id, created_at),
    CONSTRAINT fk_task_user FOREIGN KEY (user_id)
        REFERENCES sys_user (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COMMENT = '饮食图片异步识别任务';

-- 识别来源分片保存，兼容历史 Base64 入参和较小的 max_allowed_packet；成功后在同一事务内清理。
CREATE TABLE IF NOT EXISTS diet_recognition_input (
    task_id VARCHAR(64) NOT NULL,
    part_no INT NOT NULL,
    source_part MEDIUMTEXT NOT NULL,
    PRIMARY KEY (task_id, part_no),
    CONSTRAINT fk_recognition_input_task FOREIGN KEY (task_id)
        REFERENCES diet_recognition_task (task_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
