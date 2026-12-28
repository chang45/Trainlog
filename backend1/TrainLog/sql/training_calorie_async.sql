-- MySQL 5.7+：训练记录自动热量估算，向后兼容、可重复执行。
-- 只增加字段与索引，不回填旧记录、不触发历史 AI 调用。请先选择 TrainLog 数据库。
SET @calorie_migration = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'training_record' AND COLUMN_NAME = 'calorie_job_id'),
    'SELECT 1',
    'ALTER TABLE training_record
        ADD COLUMN calorie_status VARCHAR(16) DEFAULT NULL,
        ADD COLUMN calorie_source VARCHAR(16) DEFAULT NULL,
        ADD COLUMN calorie_job_id CHAR(36) DEFAULT NULL,
        ADD COLUMN calorie_attempts INT NOT NULL DEFAULT 0,
        ADD COLUMN calorie_available_at DATETIME(6) DEFAULT NULL,
        ADD INDEX idx_training_calorie_due (calorie_status, calorie_available_at, id)'
);
PREPARE calorie_stmt FROM @calorie_migration;
EXECUTE calorie_stmt;
DEALLOCATE PREPARE calorie_stmt;
