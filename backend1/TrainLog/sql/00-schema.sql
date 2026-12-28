
/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!40101 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `diet_recognition_input` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_id` varchar(64) NOT NULL COMMENT '识别任务号',
  `part_no` int(11) NOT NULL COMMENT '分段序号',
  `source_part` mediumtext NOT NULL COMMENT '图片 base64 或 URL 分段',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_part` (`task_id`,`part_no`),
  KEY `idx_task` (`task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='饮食识别输入分段存储';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `diet_recognition_task` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `task_id` varchar(64) NOT NULL,
  `request_id` char(64) DEFAULT NULL,
  `user_id` bigint(20) NOT NULL,
  `meal_type` varchar(16) NOT NULL,
  `status` varchar(16) NOT NULL,
  `record_id` bigint(20) DEFAULT NULL,
  `error_message` varchar(500) DEFAULT NULL,
  `eaten_date` date DEFAULT NULL,
  `attempt_count` int(11) NOT NULL DEFAULT '0',
  `manual_retries` int(11) NOT NULL DEFAULT '0',
  `delivery_id` varchar(64) DEFAULT NULL,
  `next_run_at` datetime(6) DEFAULT NULL,
  `dlq_received_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_task_id` (`task_id`),
  UNIQUE KEY `uk_recognition_request` (`user_id`,`request_id`),
  KEY `idx_recognition_user_status` (`user_id`,`status`),
  KEY `idx_task_user` (`user_id`,`created_at`),
  KEY `idx_status_next_run` (`status`,`next_run_at`),
  UNIQUE KEY `uk_recognition_delivery` (`delivery_id`),
  KEY `idx_recognition_failed` (`status`,`updated_at`,`id`),
  CONSTRAINT `fk_task_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `diet_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `user_id` bigint(20) NOT NULL,
  `meal_type` varchar(16) NOT NULL COMMENT 'BREAKFAST/LUNCH/DINNER',
  `food_name` varchar(100) NOT NULL,
  `calories` int(11) DEFAULT NULL,
  `protein` decimal(6,1) DEFAULT NULL,
  `carbs` decimal(6,1) DEFAULT NULL,
  `fat` decimal(6,1) DEFAULT NULL,
  `eaten_date` date NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `recognition_task_id` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_diet_recognition_task` (`recognition_task_id`),
  KEY `idx_diet_user_date` (`user_id`,`eaten_date`),
  CONSTRAINT `fk_diet_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='diet record';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `sys_assistant_conversation` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `user_id` bigint(20) NOT NULL,
  `title` varchar(80) NOT NULL DEFAULT '新对话',
  `legacy_user_id` bigint(20) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_assistant_legacy` (`legacy_user_id`),
  KEY `idx_assistant_conversation_user` (`user_id`,`updated_at`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `sys_assistant_message` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint(20) NOT NULL COMMENT '用户ID',
  `conversation_id` bigint(20) DEFAULT NULL COMMENT '助手会话ID',
  `role` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'USER 用户 / ASSISTANT 助手',
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息内容',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'DONE' COMMENT 'PENDING生成中 / DONE完成 / FAILED失败',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  `pending_user_id` bigint(20) GENERATED ALWAYS AS (CASE WHEN `status` = 'PENDING' THEN `user_id` ELSE NULL END) STORED,
  UNIQUE KEY `uk_assistant_pending_user` (`pending_user_id`),
  KEY `idx_assistant_pending_time` (`status`,`created_at`),
  KEY `idx_assistant_user` (`user_id`,`id`),
  KEY `idx_assistant_conversation` (`conversation_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI 健身小助手对话';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `sys_chat_message` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `from_user_id` bigint(20) NOT NULL COMMENT '发送者ID',
  `client_message_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
  `to_user_id` bigint(20) NOT NULL COMMENT '接收者ID',
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '消息内容',
  `type` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'TEXT' COMMENT '消息类型：TEXT文本 / IMAGE图片',
  `is_read` tinyint(1) NOT NULL DEFAULT '0' COMMENT '接收者是否已读：0未读 1已读',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发送时间',
  PRIMARY KEY (`id`),
  KEY `idx_chat_from` (`from_user_id`),
  KEY `idx_chat_to` (`to_user_id`),
  UNIQUE KEY `uk_chat_client_id` (`from_user_id`,`client_message_id`),
  KEY `idx_chat_read_cursor` (`to_user_id`,`from_user_id`,`is_read`,`id`),
  KEY `idx_chat_pair` (`from_user_id`,`to_user_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `sys_operation_log` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint(20) DEFAULT NULL COMMENT '操作用户ID',
  `username` varchar(50) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '用户名',
  `method` varchar(10) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'HTTP方法',
  `uri` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '请求路径',
  `class_method` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '类.方法',
  `params` text COLLATE utf8mb4_unicode_ci COMMENT '请求参数(已脱敏)',
  `result_code` int(11) DEFAULT NULL COMMENT '业务返回码',
  `duration_ms` bigint(20) DEFAULT NULL COMMENT '耗时(毫秒)',
  `ip` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '客户端IP',
  `user_agent` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'User-Agent',
  `success` tinyint(1) NOT NULL DEFAULT '1' COMMENT '是否成功：1成功 0失败',
  `error_message` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '异常信息',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  KEY `idx_oplog_user` (`user_id`),
  KEY `idx_oplog_uri` (`uri`),
  KEY `idx_oplog_time` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='接口操作日志';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `sys_user` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL COMMENT '登录名',
  `password_hash` varchar(255) NOT NULL COMMENT 'Argon2id 密文',
  `nickname` varchar(50) DEFAULT NULL COMMENT '昵称',
  `avatar_url` varchar(512) DEFAULT NULL COMMENT '头像 OSS 地址',
  `role` varchar(16) NOT NULL DEFAULT 'USER' COMMENT 'USER/ADMIN/COACH',
  `age` int(11) DEFAULT NULL COMMENT '年龄',
  `gender` varchar(8) DEFAULT NULL COMMENT '性别：MALE/FEMALE',
  `enabled` bit(1) NOT NULL DEFAULT b'1' COMMENT '是否启用',
  `created_at` datetime(6) NOT NULL COMMENT '创建时间',
  `last_login_at` datetime(6) DEFAULT NULL COMMENT '最后登录时间',
  `profile_version` int(11) NOT NULL DEFAULT 0,
  `password_version` int(11) NOT NULL DEFAULT 0 COMMENT '改密后旧登录失效',
  `login_count` int(11) NOT NULL DEFAULT '0' COMMENT '累计登录次数',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `sys_user_friend` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint(20) NOT NULL COMMENT '申请人ID',
  `friend_id` bigint(20) NOT NULL COMMENT '被申请人ID',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待处理 / ACCEPTED已通过 / REJECTED已拒绝',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  `pair_low` bigint(20) GENERATED ALWAYS AS (LEAST(`user_id`,`friend_id`)) STORED,
  `pair_high` bigint(20) GENERATED ALWAYS AS (GREATEST(`user_id`,`friend_id`)) STORED,
  UNIQUE KEY `uk_friend_pair` (`user_id`,`friend_id`),
  UNIQUE KEY `uk_friend_unordered` (`pair_low`,`pair_high`),
  KEY `idx_friend_user` (`user_id`),
  KEY `idx_friend_target` (`friend_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='好友关系';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `training_exercise` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` varchar(64) NOT NULL COMMENT '动作名称',
  `muscle_group` varchar(32) NOT NULL COMMENT '目标肌群：CHEST/BACK/LEG/SHOULDER/ARM/CORE/CARDIO',
  `category` varchar(16) NOT NULL COMMENT 'STRENGTH-力量 / CARDIO-有氧',
  `difficulty` varchar(16) NOT NULL COMMENT 'BEGINNER/INTERMEDIATE/ADVANCED',
  `equipment` varchar(64) DEFAULT NULL COMMENT '所需器械',
  `description` varchar(500) DEFAULT NULL COMMENT '动作简介',
  `tips` varchar(1000) DEFAULT NULL COMMENT '要点，用；分隔',
  `video_url` varchar(500) DEFAULT NULL COMMENT '教学视频地址（B 站链接或 mp4）',
  `cover_url` varchar(500) DEFAULT NULL COMMENT '封面图',
  `sort_order` int(11) NOT NULL DEFAULT '0' COMMENT '排序',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_group` (`muscle_group`),
  KEY `idx_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='健身动作库';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `training_program` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint(20) NOT NULL COMMENT '所属用户',
  `name` varchar(50) NOT NULL COMMENT '计划名，例如：一周四练-增肌',
  `description` varchar(200) DEFAULT NULL COMMENT '描述',
  `goal` varchar(16) DEFAULT 'MAINTAIN' COMMENT 'plan goal: BULK/CUT/MAINTAIN',
  `active` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否当前计划，每人最多一个',
  `created_at` datetime(6) NOT NULL COMMENT '创建时间',
  `updated_at` datetime(6) NOT NULL COMMENT '更新时间',
  `created_by` bigint(20) DEFAULT NULL,
  `source` varchar(8) NOT NULL DEFAULT 'SELF',
  `coach_relation_id` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  `version` int NOT NULL DEFAULT 0,
  `active_owner_id` bigint(20) GENERATED ALWAYS AS (CASE WHEN `source` = 'SELF' AND `active` = 1 THEN `user_id` ELSE NULL END) VIRTUAL,
  UNIQUE KEY `uk_active_personal_program` (`active_owner_id`),
  KEY `idx_program_owner_source` (`user_id`,`source`),
  KEY `idx_program_user` (`user_id`),
  CONSTRAINT `fk_program_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='训练计划';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `training_program_item` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `program_id` bigint(20) NOT NULL COMMENT '所属计划',
  `category` varchar(16) NOT NULL COMMENT '训练大类：STRENGTH / CARDIO',
  `type` varchar(16) DEFAULT NULL COMMENT '具体项目：CHEST/.../RUNNING，NULL 表示任意',
  `goal` varchar(16) DEFAULT NULL COMMENT '阶段目标：BULK 增肌 / CUT 减脂',
  `note` varchar(60) DEFAULT NULL COMMENT '备注',
  `sort` int(11) NOT NULL DEFAULT '0' COMMENT '同一天内的排序',
  PRIMARY KEY (`id`),
  KEY `idx_item_program` (`program_id`),
  CONSTRAINT `fk_item_program` FOREIGN KEY (`program_id`) REFERENCES `training_program` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='训练计划项';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `training_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint(20) NOT NULL COMMENT '所属用户，对应 sys_user.id',
  `title` varchar(80) NOT NULL COMMENT '训练项目，例如：卧推、5 公里慢跑',
  `category` varchar(16) NOT NULL COMMENT '训练大类：STRENGTH-力量训练 / CARDIO-有氧训练',
  `type` varchar(16) NOT NULL COMMENT '具体项目：CHEST/SHOULDER/BACK/LEG/INCLINE/CYCLING/RUNNING',
  `training_date` date NOT NULL COMMENT '训练日期',
  `duration_minutes` int(11) NOT NULL COMMENT '时长（分钟）',
  `distance_km` decimal(6,2) DEFAULT NULL COMMENT '有氧：距离（公里），力量训练为 NULL',
  `sets` int(11) DEFAULT NULL COMMENT '力量：组数',
  `reps` int(11) DEFAULT NULL COMMENT '力量：每组次数',
  `weight_kg` decimal(6,2) DEFAULT NULL COMMENT '力量：重量（公斤），自重动作可为 NULL',
  `calories` int(11) DEFAULT NULL COMMENT '消耗热量（千卡）',
    `calorie_status` varchar(16) DEFAULT NULL COMMENT '训练热量估算状态',
    `calorie_source` varchar(16) DEFAULT NULL COMMENT '训练热量来源',
    `calorie_job_id` char(36) DEFAULT NULL COMMENT '估算任务版本',
    `calorie_attempts` int(11) NOT NULL DEFAULT 0 COMMENT '估算尝试次数',
    `calorie_available_at` datetime(6) DEFAULT NULL COMMENT '可重试时间或处理租约到期时间',
  `intensity` tinyint(4) DEFAULT NULL COMMENT '主观强度 RPE 1-10',
  `notes` varchar(500) DEFAULT NULL COMMENT '备注',
  `created_at` datetime(6) NOT NULL COMMENT '创建时间',
  `updated_at` datetime(6) NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_training_user_date` (`user_id`,`training_date`),
  KEY `idx_training_user_type` (`user_id`,`type`),
  KEY `idx_training_user_category` (`user_id`,`category`),
    KEY `idx_training_calorie_due` (`calorie_status`,`calorie_available_at`,`id`),
  CONSTRAINT `fk_training_record_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='训练记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!40101 SET character_set_client = utf8 */;
CREATE TABLE `user_nutrition_target` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `user_id` bigint(20) NOT NULL,
  `height_cm` decimal(5,2) DEFAULT NULL COMMENT '身高（厘米）',
  `weight_kg` decimal(5,2) DEFAULT NULL COMMENT '体重（公斤）',
  `daily_calories` int(11) DEFAULT NULL COMMENT 'daily calories',
  `protein_normal` int(11) DEFAULT NULL COMMENT 'normal protein grams',
  `protein_bulk` int(11) DEFAULT NULL COMMENT 'bulk protein grams',
  `protein_cut` int(11) DEFAULT NULL COMMENT 'cut protein grams',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user` (`user_id`),
  CONSTRAINT `fk_nutrition_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='user nutrition target';
/*!40101 SET character_set_client = @saved_cs_client */;
CREATE TABLE coach_invitation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    coach_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING',
    expires_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    KEY idx_invitation_student (student_id, status),
    KEY idx_invitation_coach (coach_id, status),
    FOREIGN KEY (coach_id) REFERENCES sys_user(id),
    FOREIGN KEY (student_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coach_student_relation (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    coach_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    status VARCHAR(8) NOT NULL DEFAULT 'ACTIVE',
    diet_access BOOLEAN NOT NULL DEFAULT FALSE,
    body_metrics_access BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    ended_at DATETIME(6) NULL,
    -- MySQL UNIQUE 允许多个 NULL；解除后可重新绑定，当前只能有一位教练。
    active_student_id BIGINT GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN student_id ELSE NULL END) STORED,
    UNIQUE KEY uk_active_student (active_student_id),
    KEY idx_relation_coach (coach_id, status),
    FOREIGN KEY (coach_id) REFERENCES sys_user(id),
    FOREIGN KEY (student_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE weekly_training_task (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    program_id BIGINT NULL,
    program_item_id BIGINT NULL,
    coach_relation_id BIGINT NULL,
    created_by BIGINT NOT NULL,
    week_start DATE NOT NULL,
    scheduled_date DATE NULL,
    category VARCHAR(16) NOT NULL,
    type VARCHAR(16) NULL,
    target_duration INT NULL,
    target_distance DECIMAL(6,2) NULL,
    note VARCHAR(200) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_template_week (program_item_id, week_start),
    KEY idx_task_student_week (student_id, week_start),
    KEY idx_task_relation (coach_relation_id),
    FOREIGN KEY (student_id) REFERENCES sys_user(id),
    FOREIGN KEY (program_id) REFERENCES training_program(id) ON DELETE SET NULL,
    FOREIGN KEY (program_item_id) REFERENCES training_program_item(id) ON DELETE SET NULL,
    FOREIGN KEY (coach_relation_id) REFERENCES coach_student_relation(id),
    FOREIGN KEY (created_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE weekly_task_completion (
    task_id BIGINT NOT NULL PRIMARY KEY,
    record_id BIGINT NOT NULL,
    completed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_completion_record (record_id),
    FOREIGN KEY (task_id) REFERENCES weekly_training_task(id) ON DELETE CASCADE,
    FOREIGN KEY (record_id) REFERENCES training_record(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;


/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- 新增训练会话、动作关联、逐组记录与通知；不改写历史训练记录。
CREATE TABLE IF NOT EXISTS training_session (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    client_id VARCHAR(64) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    title VARCHAR(80) NOT NULL,
    training_date DATE NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uk_session_client (user_id, client_id),
    KEY idx_session_user_date (user_id, training_date),
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS training_record_detail (
    record_id BIGINT NOT NULL PRIMARY KEY,
    session_id BIGINT NULL,
    exercise_id BIGINT NULL,
    KEY idx_detail_session (session_id),
    KEY idx_detail_exercise (exercise_id),
    FOREIGN KEY (record_id) REFERENCES training_record(id) ON DELETE CASCADE,
    FOREIGN KEY (session_id) REFERENCES training_session(id) ON DELETE SET NULL,
    FOREIGN KEY (exercise_id) REFERENCES training_exercise(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS training_record_set (
    record_id BIGINT NOT NULL,
    set_number INT NOT NULL,
    reps INT NOT NULL,
    weight_kg DECIMAL(8,2) NULL,
    rest_seconds INT NOT NULL DEFAULT 0,
    PRIMARY KEY (record_id, set_number),
    FOREIGN KEY (record_id) REFERENCES training_record(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_notification (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    event_key VARCHAR(96) NOT NULL,
    kind VARCHAR(24) NOT NULL,
    title VARCHAR(100) NOT NULL,
    body VARCHAR(300) NOT NULL,
    link_path VARCHAR(80) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at DATETIME(6) NULL,
    UNIQUE KEY uk_notice_event (user_id, event_key),
    KEY idx_notice_user_time (user_id, created_at),
    FOREIGN KEY (user_id) REFERENCES sys_user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
