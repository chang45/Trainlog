-- MySQL 5.7+; idempotent migration preserving existing chat history and users.
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_user' AND COLUMN_NAME='profile_version'), 'DO 0', 'ALTER TABLE sys_user ADD COLUMN profile_version INT NOT NULL DEFAULT 0');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_chat_message' AND COLUMN_NAME='client_message_id'), 'DO 0', 'ALTER TABLE sys_chat_message ADD COLUMN client_message_id VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_chat_message' AND INDEX_NAME='uk_chat_client_id'), 'DO 0', 'ALTER TABLE sys_chat_message ADD UNIQUE KEY uk_chat_client_id (from_user_id, client_message_id)');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.STATISTICS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_chat_message' AND INDEX_NAME='idx_chat_read_cursor'), 'DO 0', 'ALTER TABLE sys_chat_message ADD KEY idx_chat_read_cursor (to_user_id, from_user_id, is_read, id)');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
