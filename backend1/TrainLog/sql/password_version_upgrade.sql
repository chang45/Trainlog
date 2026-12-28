-- 已有数据库升级，连接到 TrainLog 库后执行。现有账号和登录态保持不变。
SET @password_version_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'password_version'),
    'DO 0',
    'ALTER TABLE sys_user ADD COLUMN password_version INT NOT NULL DEFAULT 0 COMMENT ''改密后旧登录失效'''
);
PREPARE password_version_stmt FROM @password_version_ddl;
EXECUTE password_version_stmt;
DEALLOCATE PREPARE password_version_stmt;
