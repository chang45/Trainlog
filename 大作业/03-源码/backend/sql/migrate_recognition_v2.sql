-- v2 可靠性方案：给识别任务表补字段 + 新建输入分段表

ALTER TABLE diet_recognition_task
    ADD COLUMN eaten_date DATE NULL AFTER error_message,
    ADD COLUMN attempt_count INT NOT NULL DEFAULT 0 AFTER eaten_date,
    ADD COLUMN manual_retries INT NOT NULL DEFAULT 0 AFTER attempt_count,
    ADD COLUMN delivery_id VARCHAR(64) NULL AFTER manual_retries,
    ADD COLUMN next_run_at DATETIME(6) NULL AFTER delivery_id,
    ADD COLUMN dlq_received_at DATETIME(6) NULL AFTER next_run_at;

CREATE TABLE IF NOT EXISTS diet_recognition_input (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id     VARCHAR(64)  NOT NULL COMMENT '识别任务号',
    part_no     INT          NOT NULL COMMENT '分段序号',
    source_part MEDIUMTEXT   NOT NULL COMMENT '图片 base64 或 URL 分段',
    PRIMARY KEY (id),
    UNIQUE KEY uk_task_part (task_id, part_no),
    KEY idx_task (task_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '饮食识别输入分段存储';

ALTER TABLE diet_recognition_task ADD INDEX idx_status_next_run (status, next_run_at);
ALTER TABLE diet_recognition_task ADD INDEX idx_delivery (delivery_id);
