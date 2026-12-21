-- ==========================================================
-- 把身高、体重从 sys_user 迁移到 user_nutrition_target
-- MySQL 5.7+，执行一次
--
-- 回滚参考：
--   ALTER TABLE sys_user ADD COLUMN height_cm DECIMAL(5,2) NULL;
--   ALTER TABLE sys_user ADD COLUMN weight_kg DECIMAL(5,2) NULL;
--   UPDATE sys_user u JOIN sys_user_height_weight_backup_20261202 b
--     ON u.id = b.id SET u.height_cm = b.height_cm, u.weight_kg = b.weight_kg;
-- ==========================================================

USE trainlog;

-- 1. 先备份 sys_user 的身高体重，确认没问题再删列
CREATE TABLE IF NOT EXISTS sys_user_height_weight_backup_20261202 AS
SELECT id, height_cm, weight_kg
FROM sys_user;

-- 2. target 表新增两列
ALTER TABLE user_nutrition_target
    ADD COLUMN height_cm DECIMAL(5,2) DEFAULT NULL COMMENT '身高（厘米）' AFTER user_id,
    ADD COLUMN weight_kg DECIMAL(5,2) DEFAULT NULL COMMENT '体重（公斤）' AFTER height_cm;

-- 3. 给还没有 target 行的用户补一行
INSERT INTO user_nutrition_target
    (user_id, height_cm, weight_kg, created_at, updated_at)
SELECT u.id, u.height_cm, u.weight_kg, NOW(), NOW()
FROM sys_user u
LEFT JOIN user_nutrition_target t ON t.user_id = u.id
WHERE t.id IS NULL;

-- 4. 把 sys_user 里的身高体重复制到已有的 target 行
UPDATE user_nutrition_target t
JOIN sys_user u ON t.user_id = u.id
SET t.height_cm = u.height_cm,
    t.weight_kg = u.weight_kg;

-- 5. 确认迁移结果
SELECT u.id, u.username,
       u.height_cm AS old_height, u.weight_kg AS old_weight,
       t.height_cm AS new_height, t.weight_kg AS new_weight
FROM sys_user u
LEFT JOIN user_nutrition_target t ON t.user_id = u.id
ORDER BY u.id;

-- 6. 确认无误后删除 sys_user 的两列
ALTER TABLE sys_user
    DROP COLUMN height_cm,
    DROP COLUMN weight_kg;
