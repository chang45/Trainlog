package org.examplexxx.trainlog.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.AdminPasswordResetDTO;
import org.examplexxx.trainlog.dto.ChangePasswordDTO;
import org.examplexxx.trainlog.dto.LoginDTO;
import org.examplexxx.trainlog.entity.OperationLog;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.OperationLogService;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 接口操作日志切面。
 *
 * <p>拦截 controller 包下所有方法，只记录写操作（POST / PUT / DELETE / PATCH），
 * 记录：谁（userId / username）、调了什么（method / uri / classMethod）、参数（已脱敏）、
 * 返回码、耗时、IP、异常，并异步写入 sys_operation_log 表。
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@Slf4j
public class OperationLogAspect {

    /** 只记录写操作，GET / HEAD / OPTIONS 查询类请求不落库 */
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "DELETE", "PATCH");

    /** 拦截器内只序列化 Result，使用独立实例，不依赖容器配置 */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final int PARAM_MAX_LENGTH = 2000;
    private static final int ERROR_MAX_LENGTH = 500;
    private static final int IP_MAX_LENGTH = 64;
    private static final int USER_AGENT_MAX_LENGTH = 500;

    /** 敏感字段（password / token / secret 等），预编译以提高性能 */
    private static final Pattern SENSITIVE_FIELD_PATTERN = Pattern.compile(
            "(?i)\"(password|token|secret|accessKeySecret|apiKey|imageBase64|imageUrl)\"\\s*:\\s*\"[^\"]*\"");

    private static final String SENSITIVE_FIELD_REPLACEMENT = "\"$1\":\"***\"";

    private final OperationLogService operationLogService;

    public OperationLogAspect(OperationLogService operationLogService) {
        this.operationLogService = operationLogService;
    }

    /**
     * 切点：controller 包下所有方法。
     */
    @Pointcut("execution(* org.examplexxx.trainlog.controller..*.*(..))")
    public void controllerMethods() {
    }

    @Around("controllerMethods()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        HttpServletRequest request = currentRequest();
        // 非 Web 请求或查询类请求，直接放行不记录
        if (!shouldRecord(request)) {
            return joinPoint.proceed();
        }

        long start = System.currentTimeMillis();
        OperationLog operationLog = buildLog(joinPoint, request);

        try {
            Object result = joinPoint.proceed();
            operationLog.setSuccess(1);
            operationLog.setResultCode(extractResultCode(result));
            return result;
        } catch (Throwable e) {
            operationLog.setSuccess(0);
            operationLog.setErrorMessage(truncate(e.getMessage(), ERROR_MAX_LENGTH));
            throw e;
        } finally {
            operationLog.setDurationMs(System.currentTimeMillis() - start);
            // 异步写入，失败不影响主流程
            operationLogService.saveAsync(operationLog);
        }
    }

    // ==================== 组装日志 ====================

    private boolean shouldRecord(HttpServletRequest request) {
        return request != null && WRITE_METHODS.contains(request.getMethod());
    }

    private OperationLog buildLog(ProceedingJoinPoint joinPoint, HttpServletRequest request) {
        OperationLog operationLog = new OperationLog();
        operationLog.setCreatedAt(LocalDateTime.now());
        operationLog.setUserId(BaseContext.getCurrentId());
        operationLog.setUsername(BaseContext.getUsername());
        operationLog.setClassMethod(targetClassName(joinPoint) + "." + joinPoint.getSignature().getName());
        operationLog.setParams(serializeParams(joinPoint.getArgs()));
        operationLog.setMethod(request.getMethod());
        operationLog.setUri(request.getRequestURI());
        operationLog.setIp(clientIp(request));
        operationLog.setUserAgent(truncate(request.getHeader("User-Agent"), USER_AGENT_MAX_LENGTH));
        return operationLog;
    }

    /**
     * 取目标类名。用 AopUtils 拿到被代理的真实类，避免 CGLIB 代理类名带 $$EnhancerBySpringCGLIB。
     */
    private String targetClassName(ProceedingJoinPoint joinPoint) {
        Object target = joinPoint.getTarget();
        if (target == null) {
            return joinPoint.getSignature().getDeclaringType().getSimpleName();
        }
        return AopUtils.getTargetClass(target).getSimpleName();
    }

    // ==================== 请求信息 ====================

    private HttpServletRequest currentRequest() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes == null ? null : attributes.getRequest();
    }

    /**
     * 取客户端 IP：优先 X-Forwarded-For 第一个地址，其次 X-Real-IP，最后 remoteAddr。
     */
    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            String ip = comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
            return truncate(ip, IP_MAX_LENGTH);
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return truncate(realIp.trim(), IP_MAX_LENGTH);
        }
        return request.getRemoteAddr();
    }

    // ==================== 参数序列化与脱敏 ====================

    /**
     * 序列化请求参数：跳过 Servlet / 文件对象，敏感字段脱敏，超长截断。
     */
    private String serializeParams(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        List<Object> serializableArgs = new ArrayList<>();
        for (Object arg : args) {
            if (arg == null || isIgnoredArgument(arg)) {
                continue;
            }
            serializableArgs.add(arg);
        }
        if (serializableArgs.isEmpty()) {
            return null;
        }
        try {
            String json = OBJECT_MAPPER.writeValueAsString(serializableArgs);
            json = SENSITIVE_FIELD_PATTERN.matcher(json).replaceAll(SENSITIVE_FIELD_REPLACEMENT);
            return truncate(json, PARAM_MAX_LENGTH);
        } catch (Exception e) {
            // 序列化失败不影响业务，参数留空
            return null;
        }
    }

    /**
     * Servlet 对象、文件对象无法安全序列化，直接跳过。
     */
    private boolean isIgnoredArgument(Object arg) {
        return arg instanceof ChangePasswordDTO || arg instanceof AdminPasswordResetDTO || arg instanceof LoginDTO
                || arg instanceof HttpServletRequest
                || arg instanceof HttpServletResponse
                || arg instanceof MultipartFile;
    }

    // ==================== 结果与工具 ====================

    /**
     * 从统一返回结构中提取业务码；非 Result 返回值返回 null。
     */
    private Integer extractResultCode(Object result) {
        if (result instanceof Result) {
            return ((Result<?>) result).getCode();
        }
        return null;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "...";
    }
}
