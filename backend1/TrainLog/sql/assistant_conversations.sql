-- MySQL 5.7/8.0: preserve every historical message, group old history by owner.
CREATE TABLE IF NOT EXISTS sys_assistant_conversation (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  title VARCHAR(80) NOT NULL DEFAULT '新对话',
  legacy_user_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_assistant_legacy (legacy_user_id),
  KEY idx_assistant_conversation_user (user_id, updated_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @assistant_column = (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='sys_assistant_message' AND COLUMN_NAME='conversation_id');
SET @assistant_sql = IF(@assistant_column = 0, 'ALTER TABLE sys_assistant_message ADD COLUMN conversation_id BIGINT NULL, ADD KEY idx_assistant_conversation (conversation_id,id)', 'SELECT 1');
PREPARE assistant_stmt FROM @assistant_sql;
EXECUTE assistant_stmt;
DEALLOCATE PREPARE assistant_stmt;

START TRANSACTION;
INSERT IGNORE INTO sys_assistant_conversation (user_id, title, legacy_user_id, created_at, updated_at)
SELECT user_id, '历史对话', user_id, MIN(created_at), MAX(created_at)
FROM sys_assistant_message WHERE conversation_id IS NULL GROUP BY user_id;
UPDATE sys_assistant_message m JOIN sys_assistant_conversation c ON c.legacy_user_id=m.user_id
SET m.conversation_id=c.id WHERE m.conversation_id IS NULL;
COMMIT;
