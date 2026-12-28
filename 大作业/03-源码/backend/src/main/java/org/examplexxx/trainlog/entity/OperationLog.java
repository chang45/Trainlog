package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 接口操作日志，对应表 sys_operation_log。
 */
@Data
public class OperationLog {

    private Long id;

    /** 操作用户 ID */
    private Long userId;

    /** 用户名 */
    private String username;

    /** HTTP 方法 */
    private String method;

    /** 请求路径 */
    private String uri;

    /** 类.方法 */
    private String classMethod;

    /** 请求参数（已脱敏，超长截断） */
    private String params;

    /** 业务返回码 */
    private Integer resultCode;

    /** 耗时（毫秒） */
    private Long durationMs;

    /** 客户端 IP */
    private String ip;

    /** User-Agent */
    private String userAgent;

    /** 是否成功：1 成功，0 失败 */
    private Integer success;

    /** 异常信息 */
    private String errorMessage;

    /** 操作时间 */
    private LocalDateTime createdAt;
}
