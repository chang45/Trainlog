package org.examplexxx.trainlog.exception;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理，统一返回 Result 结构。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 业务异常：把 BizException 里的状态码和消息原样返回给前端。
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBiz(BizException e) {
        return ResponseEntity.status(e.getCode()).contentType(MediaType.APPLICATION_JSON)
                .body(Result.<Void>error(e.getCode(), e.getMessage()));
    }

    /**
     * 请求体不是合法 JSON（比如少了括号、字段类型不对）。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadable(HttpMessageNotReadableException e) {
        return badRequest(ErrorCode.REQUEST_FORMAT_INVALID);
    }

    /**
     * 参数类型不匹配，例如 /records/abc 里的 id 不是数字。
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Result<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return badRequest(ErrorCode.PARAM_FORMAT_INVALID, e.getName());
    }

    /**
     * 缺少必填的请求参数，例如 ?id= 没传。
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<Result<Void>> handleMissingParameter(MissingServletRequestParameterException e) {
        return badRequest(ErrorCode.PARAM_MISSING, e.getParameterName());
    }

    /**
     * 请求方法不支持，例如用 GET 调 POST 接口。
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<Result<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(405).body(Result.<Void>error(ErrorCode.METHOD_NOT_SUPPORTED));
    }

    /**
     * 唯一键冲突，例如用户名重复注册（并发时由数据库唯一索引兜底）。
     */
    @ExceptionHandler(org.springframework.dao.ConcurrencyFailureException.class)
    public ResponseEntity<Result<Void>> handleConcurrent(Exception e) {
        log.warn("Concurrent database operation: {}", e.getClass().getSimpleName());
        return ResponseEntity.status(409).body(Result.error(ErrorCode.CONCURRENT_OPERATION));
    }

    @ExceptionHandler({org.springframework.dao.QueryTimeoutException.class, org.springframework.data.redis.RedisConnectionFailureException.class,
            org.springframework.core.task.TaskRejectedException.class})
    public ResponseEntity<Result<Void>> handleResourceBusy(Exception e) {
        log.warn("Concurrent resource unavailable: {}", e.getClass().getSimpleName());
        return ResponseEntity.status(503).body(Result.error(ErrorCode.CONCURRENCY_UNAVAILABLE));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Result<Void>> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("唯一键冲突：{}", e.getMessage());
        return ResponseEntity.status(409).body(Result.<Void>error(ErrorCode.DATA_EXISTS));
    }

    /**
     * 访问了不存在的路径 / 静态资源。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Result<Void>> handleNoResource(NoResourceFoundException e) {
        return ResponseEntity.status(404).body(Result.<Void>error(ErrorCode.RESOURCE_NOT_FOUND));
    }

    /**
     * 兜底：其余异常统一 500，避免把堆栈信息暴露给前端。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleOther(Exception e) {
        log.error("未处理异常", e);
        return ResponseEntity.status(500).body(Result.<Void>error(ErrorCode.INTERNAL_ERROR));
    }

    private ResponseEntity<Result<Void>> badRequest(ErrorCode errorCode) {
        return ResponseEntity.badRequest().body(Result.<Void>error(errorCode));
    }

    private ResponseEntity<Result<Void>> badRequest(ErrorCode errorCode, Object... args) {
        return ResponseEntity.badRequest().body(Result.<Void>error(errorCode, args));
    }
}
