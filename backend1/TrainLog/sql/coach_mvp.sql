-- 教练功能增量迁移，执行一次；依赖已有 sys_user、training_program、training_record。
USE trainlog;

ALTER TABLE training_program
    ADD COLUMN created_by BIGINT NULL COMMENT '计划创建人',
    ADD COLUMN source VARCHAR(8) NOT NULL DEFAULT 'SELF' COMMENT 'SELF/COACH',
    ADD COLUMN coach_relation_id BIGINT NULL COMMENT '教练关系';
UPDATE training_program SET created_by = user_id WHERE created_by IS NULL;
CREATE INDEX idx_program_owner_source ON training_program (user_id, source);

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

