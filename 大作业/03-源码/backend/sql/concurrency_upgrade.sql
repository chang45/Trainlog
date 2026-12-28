-- MySQL 5.7+ 并发控制增量迁移；先停止旧版服务、备份数据库，再选择目标库执行。
-- 迁移可重复执行，不删除历史业务记录。
-- 若唯一索引创建失败，先核对历史重复好友、激活计划或未完成助手任务，勿强制跳过。
SET NAMES utf8mb4;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user_friend' AND COLUMN_NAME = 'pair_low'),
    'DO 0', 'ALTER TABLE sys_user_friend ADD COLUMN pair_low BIGINT GENERATED ALWAYS AS (LEAST(user_id,friend_id)) STORED');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user_friend' AND COLUMN_NAME = 'pair_high'),
    'DO 0', 'ALTER TABLE sys_user_friend ADD COLUMN pair_high BIGINT GENERATED ALWAYS AS (GREATEST(user_id,friend_id)) STORED');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user_friend' AND INDEX_NAME = 'uk_friend_unordered'),
    'DO 0', 'ALTER TABLE sys_user_friend ADD UNIQUE KEY uk_friend_unordered (pair_low,pair_high)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'training_program' AND COLUMN_NAME = 'version'),
    'DO 0', 'ALTER TABLE training_program ADD COLUMN version INT NOT NULL DEFAULT 0');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'training_program' AND COLUMN_NAME = 'active_owner_id'),
    'DO 0', 'ALTER TABLE training_program ADD COLUMN active_owner_id BIGINT GENERATED ALWAYS AS (CASE WHEN source = ''SELF'' AND active = 1 THEN user_id ELSE NULL END) VIRTUAL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'training_program' AND INDEX_NAME = 'uk_active_personal_program'),
    'DO 0', 'ALTER TABLE training_program ADD UNIQUE KEY uk_active_personal_program (active_owner_id)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_assistant_message' AND COLUMN_NAME = 'status'),
    'DO 0', 'ALTER TABLE sys_assistant_message ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT ''DONE''');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_assistant_message' AND COLUMN_NAME = 'pending_user_id'),
    'DO 0', 'ALTER TABLE sys_assistant_message ADD COLUMN pending_user_id BIGINT GENERATED ALWAYS AS (CASE WHEN status = ''PENDING'' THEN user_id ELSE NULL END) STORED');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_assistant_message' AND INDEX_NAME = 'uk_assistant_pending_user'),
    'DO 0', 'ALTER TABLE sys_assistant_message ADD UNIQUE KEY uk_assistant_pending_user (pending_user_id)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_assistant_message' AND INDEX_NAME = 'idx_assistant_pending_time'),
    'DO 0', 'ALTER TABLE sys_assistant_message ADD KEY idx_assistant_pending_time (status,created_at)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND COLUMN_NAME = 'request_id'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD COLUMN request_id CHAR(64) DEFAULT NULL');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND INDEX_NAME = 'uk_recognition_request'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD UNIQUE KEY uk_recognition_request (user_id,request_id)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'diet_recognition_task' AND INDEX_NAME = 'idx_recognition_user_status'),
    'DO 0', 'ALTER TABLE diet_recognition_task ADD KEY idx_recognition_user_status (user_id,status)');
PREPARE migration FROM @ddl;
EXECUTE migration;
DEALLOCATE PREPARE migration;

