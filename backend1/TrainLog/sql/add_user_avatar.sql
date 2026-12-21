-- 现有数据库执行一次；新部署使用 sys_user.sql 或 00-schema.sql。
ALTER TABLE sys_user
    ADD COLUMN avatar_url VARCHAR(512) DEFAULT NULL COMMENT '头像 OSS 地址' AFTER nickname;
