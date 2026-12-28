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
