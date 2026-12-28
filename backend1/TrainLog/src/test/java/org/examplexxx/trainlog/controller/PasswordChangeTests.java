package org.examplexxx.trainlog.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.examplexxx.trainlog.aspect.DuplicateSubmissionAspect;
import org.examplexxx.trainlog.aspect.OperationLogAspect;
import org.examplexxx.trainlog.config.PasswordConfig;
import org.examplexxx.trainlog.constant.JwtClaimsConstant;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.ChangePasswordDTO;
import org.examplexxx.trainlog.entity.OperationLog;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.GlobalExceptionHandler;
import org.examplexxx.trainlog.interceptor.JwtTokenAdminInterceptor;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.mapper.UserNutritionTargetMapper;
import org.examplexxx.trainlog.properties.AuthSecurityProperties;
import org.examplexxx.trainlog.properties.JwtProperties;
import org.examplexxx.trainlog.service.CaptchaService;
import org.examplexxx.trainlog.service.OperationLogService;
import org.examplexxx.trainlog.service.impl.AuthServiceImpl;
import org.examplexxx.trainlog.service.impl.AdminServiceImpl;
import org.examplexxx.trainlog.utils.*;
import org.examplexxx.trainlog.websocket.ChatConnectionRegistry;
import org.examplexxx.trainlog.websocket.PasswordResetEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 使用真实密码编码器、令牌、鉴权拦截器与写操作切面，不连接外部服务。 */
class PasswordChangeTests {
    private static final String OLD = "Old12345";
    private static final String NEXT = " New123\" ";
    private static final String HEADER = "admin-token";
    private static final String PATH = "/api/auth/password";
    private static final PasswordEncoder ENCODER = new PasswordConfig().passwordEncoder();
    private static final String OLD_HASH = ENCODER.encode(OLD);
    private final ObjectMapper json = new ObjectMapper();
    private final AuthMapper users = mock(AuthMapper.class);
    private final RedisRateLimiterUtil limits = mock(RedisRateLimiterUtil.class);
    private final ChatConnectionRegistry chats = mock(ChatConnectionRegistry.class);
    private final OperationLogService logs = mock(OperationLogService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final SysUser user = new SysUser();
    private MockMvc mvc;
    private String token;

    @BeforeEach
    void setup() {
        user.setId(42L);
        user.setUsername("tester");
        user.setEnabled(1);
        user.setPasswordHash(OLD_HASH);
        when(users.findById(42L)).thenReturn(user);
        when(users.findByUsername("tester")).thenReturn(user);
        when(users.updateLoginInfo(user)).thenReturn(1);
        var jwt = new JwtProperties();
        jwt.setAdminSecretKey(UUID.randomUUID().toString());
        jwt.setAdminTokenName(HEADER);
        jwt.setAdminTtl(60_000);
        // 旧版令牌缺少密码版本，首次改密后也应失效。
        token = JwtUtil.createJWT(jwt.getAdminSecretKey(), jwt.getAdminTtl(), Map.of(JwtClaimsConstant.USER_ID, 42L));
        var security = new AuthSecurityProperties();
        security.setPasswordChangePerMinute(3);
        var redis = mock(StringRedisTemplate.class);
        var captcha = mock(CaptchaService.class);
        var locks = mock(RedisLockUtil.class);
        when(captcha.verify(any(), any())).thenReturn(true);
        when(locks.tryAcquireLease(anyString(), any(), anyLong())).thenAnswer(i -> mock(RedisLockUtil.Lease.class));
        when(limits.allow(anyString(), anyInt(), any())).thenReturn(true);
        var service = new AuthServiceImpl(users, mock(UserNutritionTargetMapper.class), ENCODER,
                captcha, jwt, locks, limits, security, redis, null, mock(LoginAttemptUtil.class), chats);
        var admin = new AdminServiceImpl(users, mock(CoachMapper.class), ENCODER, events);
        var authProxy = new AspectJProxyFactory(new AuthController(service));
        var adminProxy = new AspectJProxyFactory(new AdminController(admin));
        for (var proxy : new AspectJProxyFactory[]{authProxy, adminProxy}) {
            proxy.addAspect(new OperationLogAspect(logs));
            proxy.addAspect(new DuplicateSubmissionAspect(new RequestIdempotencyUtil(locks, redis)));
        }
        mvc = MockMvcBuilders.standaloneSetup((AuthController) authProxy.getProxy(), (AdminController) adminProxy.getProxy())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addMappedInterceptors(new String[]{PATH, "/api/auth/me", "/api/admin/**"},
                        new JwtTokenAdminInterceptor(jwt, redis, users)).build();
    }

    private ResultActions reset(long id, String password) throws Exception {
        return mvc.perform(put("/api/admin/users/{id}/password", id).header(HEADER, token)
                .contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("newPassword", password))));
    }

    private SysUser prepareReset(String role) {
        user.setRole("ADMIN");
        when(users.lockById(42L)).thenReturn(user);
        SysUser target = new SysUser();
        target.setId(9L);
        target.setRole(role);
        target.setEnabled(1);
        target.setPasswordVersion(4);
        when(users.lockById(9L)).thenReturn(target);
        return target;
    }

    @Test
    void adminResetsOnlyTheTargetAndLogOmitsPassword() throws Exception {
        prepareReset("COACH");
        when(users.changePassword(eq(9L), eq(4), anyString())).thenReturn(1);
        reset(9L, NEXT).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").doesNotExist());
        verify(users).changePassword(eq(9L), eq(4), argThat(hash -> ENCODER.matches(NEXT, hash)));
        verify(events).publishEvent(new PasswordResetEvent(9L, 5));
        verify(logs).saveAsync(argThat(log -> log.getUserId() == 42L && "[9]".equals(log.getParams())));
        mvc.perform(get("/api/auth/me").header(HEADER, token)).andExpect(status().isOk());
    }

    @Test
    void refusesUnauthorizedResetAndInvalidTargets() throws Exception {
        reset(9L, NEXT).andExpect(status().isForbidden());
        SysUser target = prepareReset("ADMIN");
        reset(42L, NEXT).andExpect(status().isForbidden());
        reset(9L, NEXT).andExpect(status().isForbidden());
        reset(15L, NEXT).andExpect(status().isNotFound());
        target.setRole("USER");
        target.setEnabled(0);
        reset(9L, NEXT).andExpect(status().isForbidden());
        target.setEnabled(1);
        reset(9L, "short").andExpect(status().isBadRequest());
        SysUser stale = new SysUser();
        stale.setEnabled(1);
        stale.setRole("ADMIN");
        stale.setPasswordVersion(1);
        when(users.lockById(42L)).thenReturn(stale);
        reset(9L, NEXT).andExpect(status().isUnauthorized());
        verify(users, never()).changePassword(anyLong(), anyInt(), anyString());
        verifyNoInteractions(events);
    }

    @Test
    void failedResetDoesNotInvalidateSessions() throws Exception {
        prepareReset("USER");
        reset(9L, NEXT).andExpect(status().isConflict());
        verify(users).changePassword(eq(9L), eq(4), anyString());
        verifyNoInteractions(events);
    }

    private ResultActions change(String current, String next) throws Exception {
        return mvc.perform(put(PATH).header(HEADER, token).contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("currentPassword", current, "newPassword", next))));
    }

    private ResultActions login(String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("username", "tester", "password", password))));
    }

    @Test
    void rotatesPasswordAndRejectsOldCredentials() throws Exception {
        when(users.changePassword(eq(42L), eq(0), anyString())).thenAnswer(i -> {
            user.setPasswordHash(i.getArgument(2));
            user.setPasswordVersion(1);
            return 1;
        });
        change(OLD, NEXT).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").doesNotExist());
        assertNull(BaseContext.getPasswordVersion());
        assertTrue(ENCODER.matches(NEXT, user.getPasswordHash()));
        verify(chats).closeOlderSessions(42L, 1);
        verify(logs).saveAsync(argThat((OperationLog log) -> log.getParams() == null && log.getUserId() == 42L));
        mvc.perform(get("/api/auth/me").header(HEADER, token)).andExpect(status().isUnauthorized());
        login(OLD).andExpect(status().isUnauthorized());
        var response = login(NEXT).andExpect(status().isOk()).andReturn().getResponse();
        String fresh = json.readTree(response.getContentAsByteArray()).path("data").path("token").asText();
        mvc.perform(get("/api/auth/me").header(HEADER, fresh)).andExpect(status().isOk());
    }

    @Test
    void invalidInputDoesNotConsumeAttempts() throws Exception {
        change(" ", NEXT).andExpect(status().isBadRequest());
        change(OLD, OLD).andExpect(jsonPath("$.message").value(ErrorCode.PASSWORD_UNCHANGED.getMessage()));
        for (String next : new String[]{"abc1234", "abcdefgh", "12345678", "a".repeat(64) + "1"}) {
            change(OLD, next).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(ErrorCode.NEW_PASSWORD_INVALID.getMessage()));
        }
        verifyNoInteractions(limits, chats);
        verify(users, never()).changePassword(anyLong(), anyInt(), anyString());
    }

    @Test
    void wrongPasswordAndThrottledRequestLeaveSessionIntact() throws Exception {
        when(limits.allow(RedisKeyConstant.CHANGE_PASSWORD + 42L, 3, Duration.ofMinutes(1)))
                .thenReturn(true, false);
        change("wrong", NEXT).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ErrorCode.CURRENT_PASSWORD_INCORRECT.getMessage()));
        change(OLD, NEXT).andExpect(status().isTooManyRequests());
        mvc.perform(get("/api/auth/me").header(HEADER, token)).andExpect(status().isOk());
        verify(users, never()).changePassword(anyLong(), anyInt(), anyString());
        verifyNoInteractions(chats);
    }

    @Test
    void refusesVersionChangedBetweenAuthenticationAndVerification() throws Exception {
        when(limits.allow(anyString(), anyInt(), any())).thenAnswer(i -> {
            user.setPasswordVersion(1);
            return true;
        });
        change(OLD, NEXT).andExpect(status().isUnauthorized());
        verify(users, never()).changePassword(anyLong(), anyInt(), anyString());
        verifyNoInteractions(chats);
    }

    @Test
    void concurrentUpdateLosesVersionCheckWithoutClosingFreshSessions() throws Exception {
        when(users.changePassword(eq(42L), eq(0), anyString())).thenReturn(0);
        change(OLD, NEXT).andExpect(status().isUnauthorized());
        verify(users).changePassword(eq(42L), eq(0), anyString());
        verifyNoInteractions(chats);
    }

    @Test
    void rejectsMissingCredentialsAndDisabledAccount() throws Exception {
        mvc.perform(put(PATH).contentType("application/json").content("{}")).andExpect(status().isUnauthorized());
        user.setEnabled(0);
        change(OLD, NEXT).andExpect(status().isUnauthorized());
        verifyNoInteractions(limits, chats);
    }

    @Test
    void requestCannotExposePasswordsInJsonOrDebugText() {
        var dto = new ChangePasswordDTO();
        dto.setCurrentPassword(OLD);
        dto.setNewPassword(NEXT);
        var properties = json.getSerializationConfig().introspect(json.constructType(ChangePasswordDTO.class));
        assertTrue(properties.findProperties().stream().noneMatch(property -> property.couldSerialize()));
        assertFalse(dto.toString().contains(OLD));
        assertFalse(dto.toString().contains(NEXT));
    }
}
