-- ==========================================================
-- 接口操作日志表
-- 记录所有用户的接口调用：谁、调了什么、参数、结果、耗时
-- ==========================================================

CREATE TABLE IF NOT EXISTS sys_operation_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id       BIGINT       DEFAULT NULL COMMENT '操作用户ID',
    username      VARCHAR(50)  DEFAULT NULL COMMENT '用户名',
    method        VARCHAR(10)  NOT NULL COMMENT 'HTTP方法',
    uri           VARCHAR(255) NOT NULL COMMENT '请求路径',
    class_method  VARCHAR(255) DEFAULT NULL COMMENT '类.方法',
    params        TEXT         COMMENT '请求参数(已脱敏)',
    result_code   INT          DEFAULT NULL COMMENT '业务返回码',
    duration_ms   BIGINT       DEFAULT NULL COMMENT '耗时(毫秒)',
    ip            VARCHAR(64)  DEFAULT NULL COMMENT '客户端IP',
    user_agent    VARCHAR(500) DEFAULT NULL COMMENT 'User-Agent',
    success       TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否成功：1成功 0失败',
    error_message VARCHAR(500) DEFAULT NULL COMMENT '异常信息',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
    PRIMARY KEY (id),
    KEY idx_oplog_user (user_id),
    KEY idx_oplog_uri (uri),
    KEY idx_oplog_time (created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '接口操作日志';
