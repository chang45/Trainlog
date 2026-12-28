package org.examplexxx.trainlog.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.examplexxx.trainlog.constant.JwtClaimsConstant;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.properties.JwtProperties;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * jwt令牌校验的拦截器
 */
@Component
@Slf4j
public class JwtTokenAdminInterceptor implements AsyncHandlerInterceptor {

    public JwtTokenAdminInterceptor(JwtProperties jwtProperties,
                                    StringRedisTemplate redisTemplate,
                                    AuthMapper authMapper) {
        this.jwtProperties = jwtProperties;
        this.redisTemplate = redisTemplate;
        this.authMapper = authMapper;
    }


    /** 拦截器里只序列化一个 Result，直接用独立实例，不依赖 Spring 容器的 ObjectMapper */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final JwtProperties jwtProperties;
    private final StringRedisTemplate redisTemplate;
    private final AuthMapper authMapper;

    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 异步请求的二次分派不是新的调用，首次请求已完成鉴权。
        if (request.getDispatcherType() == DispatcherType.ASYNC) return true;
        // 跨域预检请求（OPTIONS）直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        //判断当前拦截到的是Controller的方法还是其他资源
        if (!(handler instanceof HandlerMethod)) {
            //当前拦截到的不是动态方法，直接放行
            return true;
        }

        //1、从请求头中获取令牌
        String token = request.getHeader(jwtProperties.getAdminTokenName());

        //2、校验令牌
        try {
            // 只打印脱敏后的 token，避免完整令牌写入日志被复用
            if (log.isDebugEnabled()) {
                log.debug("jwt校验:{}", maskToken(token));
            }
            //2.1 登出后的 token 在 Redis 黑名单里，直接拒绝
            if (token != null && !token.isBlank()) {
                String hash = DigestUtils.md5DigestAsHex(token.getBytes(StandardCharsets.UTF_8));
                if (Boolean.TRUE.equals(redisTemplate.hasKey(RedisKeyConstant.TOKEN_BLACKLIST + hash))) {
                    writeUnauthorized(response);
                    return false;
                }
            }
            Claims claims = JwtUtil.parseJWT(jwtProperties.getAdminSecretKey(), token);
            Long userId = Long.valueOf(claims.get(JwtClaimsConstant.USER_ID).toString());
            BaseContext.setCurrentId(userId);
            BaseContext.setUsername(claims.getSubject());
            Object role = claims.get(JwtClaimsConstant.ROLE);
            if (role == null || role.toString().isBlank()) {
                // 兼容旧 token（签发时没带 role）：回查数据库拿真实角色
                SysUser user = authMapper.findById(userId);
                if (user != null) {
                    role = user.getRole();
                }
            }
            BaseContext.setRole(role == null || role.toString().isBlank()
                    ? UserRoleConstant.USER : role.toString());
            // 角色与账号状态以数据库实时值为准，旧 JWT 不能继续持有被撤销的资格。
            SysUser currentUser = authMapper.findById(userId);
            if (currentUser == null || !Integer.valueOf(1).equals(currentUser.getEnabled())
                    || currentUser.getPasswordVersion() != JwtUtil.passwordVersion(claims)) {
                BaseContext.clear();
                writeUnauthorized(response);
                return false;
            }
            BaseContext.setRole(currentUser.getRole() == null || currentUser.getRole().isBlank()
                    ? UserRoleConstant.USER : currentUser.getRole());
            BaseContext.setPasswordVersion(currentUser.getPasswordVersion());
            BaseContext.setToken(token);
            log.debug("当前用户id：{}", userId);
            //3、通过，放行
            return true;
        } catch (Exception ex) {
            BaseContext.clear();
            //4、不通过，返回统一的 401 JSON（而不是空响应）
            writeUnauthorized(response);
            return false;
        }
    }

    /**
     * 请求结束清理 ThreadLocal，避免线程池复用导致上个用户 id 串到下一个请求
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        BaseContext.clear();
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        BaseContext.clear();
    }

    /**
     * 写回统一的 401 响应体：{ code:401, message:"...", data:null }
     */
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                OBJECT_MAPPER.writeValueAsString(Result.error(org.examplexxx.trainlog.enums.ErrorCode.UNAUTHORIZED)));
    }

    /**
     * token 脱敏：保留前 6 位和后 4 位，中间用 ... 代替
     */
    private String maskToken(String token) {
        if (token == null || token.isEmpty()) {
            return "null";
        }
        if (token.length() <= 10) {
            return "***";
        }
        return token.substring(0, 6) + "..." + token.substring(token.length() - 4);
    }
}
