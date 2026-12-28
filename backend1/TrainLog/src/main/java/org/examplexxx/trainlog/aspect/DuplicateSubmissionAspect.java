package org.examplexxx.trainlog.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.AdminPasswordResetDTO;
import org.examplexxx.trainlog.dto.ChangePasswordDTO;
import org.examplexxx.trainlog.utils.RequestIdempotencyUtil;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import static org.examplexxx.trainlog.constant.RequestConcurrencyConstant.*;

@Aspect
@Component
@Order(10)
public class DuplicateSubmissionAspect {
    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);
    private final RequestIdempotencyUtil guard;
    public DuplicateSubmissionAspect(RequestIdempotencyUtil guard) { this.guard = guard; }

    @Around("within(org.examplexxx.trainlog.controller..*) && execution(public * *(..))")
    public Object protect(ProceedingJoinPoint point) throws Throwable {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)
                || BaseContext.getCurrentId() == null) return point.proceed();
        HttpServletRequest request = attrs.getRequest();
        String path = request.getRequestURI();
        if (!WRITES.contains(request.getMethod()) || EXCLUDED.contains(path)) return point.proceed();
        String id = request.getHeader(HEADER);
        String fingerprint = null;
        if (request.getContentType() == null || !request.getContentType().toLowerCase(java.util.Locale.ROOT).startsWith("multipart/")) {
            ArrayList<Object> args = new ArrayList<>();
            args.add(request.getParameterMap());
            for (Object arg : point.getArgs()) {
                // 改密按账号和接口互斥，密码只写，不参与请求指纹序列化。
                if (arg instanceof ChangePasswordDTO || arg instanceof AdminPasswordResetDTO) continue;
                if (!(arg instanceof ServletRequest || arg instanceof ServletResponse || arg instanceof MultipartFile)) args.add(arg);
            }
            fingerprint = JSON.writeValueAsString(args);
        }
        return guard.execute(BaseContext.getCurrentId() + "|" + request.getMethod() + "|" + path,
                id, fingerprint, point::proceed);
    }
}
