-- MySQL 5.7+，按列和索引检测，支持重复执行。部署前先停止旧版识别消费者。
SET NAMES utf8mb4;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'eaten_date'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD eaten_date DATE DEFAULT NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'attempt_count'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD attempt_count INT NOT NULL DEFAULT 0');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'manual_retries'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD manual_retries INT NOT NULL DEFAULT 0');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'delivery_id'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD delivery_id VARCHAR(36) DEFAULT NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'next_run_at'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD next_run_at DATETIME(6) DEFAULT NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'dlq_received_at'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD dlq_received_at DATETIME(6) DEFAULT NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND INDEX_NAME = 'idx_recognition_due'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD KEY idx_recognition_due (status, next_run_at)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND INDEX_NAME = 'uk_recognition_delivery'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD UNIQUE KEY uk_recognition_delivery (delivery_id)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND INDEX_NAME = 'idx_recognition_failed'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD KEY idx_recognition_failed (status, updated_at, id)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_record' AND COLUMN_NAME = 'recognition_task_id'),
    'DO 0', 'ALTER TABLE diet_record ADD recognition_task_id VARCHAR(64) DEFAULT NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_record' AND INDEX_NAME = 'uk_diet_recognition_task'),
    'DO 0', 'ALTER TABLE diet_record ADD UNIQUE KEY uk_diet_recognition_task (recognition_task_id)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

-- 识别来源分片保存，兼容历史 Base64 入参和较小的 max_allowed_packet；成功后在同一事务内清理。
CREATE TABLE IF NOT EXISTS diet_recognition_input (
    task_id VARCHAR(64) NOT NULL,
    part_no INT NOT NULL,
    source_part MEDIUMTEXT NOT NULL,
    PRIMARY KEY (task_id, part_no),
    CONSTRAINT fk_recognition_input_task FOREIGN KEY (task_id)
        REFERENCES diet_recognition_task (task_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
