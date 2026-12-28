package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.enums.ErrorCode;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import org.examplexxx.trainlog.constant.JwtClaimsConstant;
import org.examplexxx.trainlog.constant.PasswordConstant;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.LoginDTO;
import org.examplexxx.trainlog.dto.ChangePasswordDTO;
import org.examplexxx.trainlog.websocket.ChatConnectionRegistry;
import org.examplexxx.trainlog.dto.AvatarDTO;
import org.examplexxx.trainlog.dto.ProfileDTO;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.UserNutritionTarget;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.UserNutritionTargetMapper;
import org.examplexxx.trainlog.properties.AuthSecurityProperties;
import org.examplexxx.trainlog.properties.AliOssProperties;
import org.examplexxx.trainlog.properties.JwtProperties;
import org.examplexxx.trainlog.service.AuthService;
import org.examplexxx.trainlog.service.CaptchaService;
import org.examplexxx.trainlog.utils.JwtUtil;
import org.examplexxx.trainlog.utils.PasswordUtil;
import org.examplexxx.trainlog.utils.RedisLockUtil;
import org.examplexxx.trainlog.utils.RedisRateLimiterUtil;
import org.examplexxx.trainlog.utils.LoginAttemptUtil;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import org.springframework.transaction.annotation.Transactional;
import java.util.Objects;
import org.examplexxx.trainlog.vo.LoginVO;
import org.examplexxx.trainlog.vo.UserVO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    public AuthServiceImpl(AuthMapper authMapper, UserNutritionTargetMapper nutritionTargetMapper,
                           PasswordEncoder passwordEncoder, CaptchaService captchaService, JwtProperties jwtProperties,
                           RedisLockUtil redisLockUtil, RedisRateLimiterUtil redisRateLimiterUtil,
                           AuthSecurityProperties authSecurityProperties, StringRedisTemplate redisTemplate,
                           AliOssProperties aliOssProperties, LoginAttemptUtil loginAttemptUtil,
                           ChatConnectionRegistry chatConnections) {
        this.authMapper = authMapper;
        this.nutritionTargetMapper = nutritionTargetMapper;
        this.passwordEncoder = passwordEncoder;
        this.captchaService = captchaService;
        this.jwtProperties = jwtProperties;
        this.redisLockUtil = redisLockUtil;
        this.redisRateLimiterUtil = redisRateLimiterUtil;
        this.authSecurityProperties = authSecurityProperties;
        this.redisTemplate = redisTemplate;
        this.aliOssProperties = aliOssProperties;
        this.loginAttemptUtil = loginAttemptUtil;
        this.chatConnections = chatConnections;
    }


    private final AuthMapper authMapper;
    private final UserNutritionTargetMapper nutritionTargetMapper;
    private final PasswordEncoder passwordEncoder;
    private final CaptchaService captchaService;
    private final JwtProperties jwtProperties;
    private final RedisLockUtil redisLockUtil;
    private final RedisRateLimiterUtil redisRateLimiterUtil;
    private final AuthSecurityProperties authSecurityProperties;
    private final StringRedisTemplate redisTemplate;
    private final AliOssProperties aliOssProperties;
    private final LoginAttemptUtil loginAttemptUtil;
    private final ChatConnectionRegistry chatConnections;

    /**
     * 用户不存在时也跑一次哈希，避免攻击者通过响应时间判断账号是否存在。
     */
    private String dummyHash;

    @PostConstruct
    private void initDummyHash() {
        // 注意：字段注入发生在对象构造之后，所以 dummyHash 不能写成字段初始化表达式
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Override
    public void logout() {
        String token = BaseContext.getToken();
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            Date expiration = JwtUtil.getExpiration(jwtProperties.getAdminSecretKey(), token);
            long ttl = expiration.getTime() - System.currentTimeMillis();
            if (ttl > 0) {
                // 用 token 的 MD5 做 key，避免把原始 token 存进 Redis
                String hash = DigestUtils.md5DigestAsHex(token.getBytes(StandardCharsets.UTF_8));
                redisTemplate.opsForValue().set(
                        RedisKeyConstant.TOKEN_BLACKLIST + hash,
                        "1",
                        Duration.ofMillis(ttl));
            }
        } catch (Exception e) {
            // token 已过期或非法，无需加入黑名单
        }
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        if (dto == null || dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new BizException(ErrorCode.USERNAME_REQUIRED);
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new BizException(ErrorCode.PASSWORD_REQUIRED);
        }

        String username = dto.getUsername().trim();
        String usernameKey = username.toLowerCase(Locale.ROOT);
        String ip = clientIp();

        // 1. 限流：同一 IP、同一用户名每分钟最多尝试 N 次，保护 Argon2 CPU
        checkLoginRateLimit(ip, usernameKey);

        // 2. 连续失败锁定
        if (redisRateLimiterUtil.get(RedisKeyConstant.LOGIN_BLOCK + usernameKey) > 0) {
            throw new BizException(ErrorCode.ACCOUNT_LOCKED);
        }

        // 3. 同一用户名串行登录，避免并发下登录次数丢失、重复校验
        String lockKey = RedisKeyConstant.LOGIN_LOCK + usernameKey;
        RedisLockUtil.Lease lease = redisLockUtil.tryAcquireLease(lockKey, Duration.ofSeconds(10), 200);
        if (lease == null) throw new BizException(ErrorCode.LOGIN_RATE_LIMITED);

        try (lease) {
            // 获得锁后重查封禁，避免等待期间触发锁定。
            loginAttemptUtil.checkAvailable(usernameKey, lease);
            // 4. 验证码一次性校验
            if (!captchaService.verify(dto.getCaptchaId(), dto.getCaptchaCode())) {
                throw new BizException(ErrorCode.CAPTCHA_INVALID);
            }

            // 5. 查用户
            SysUser user = authMapper.findByUsername(username);

            // 6. 密码比对：用户不存在也跑一次 dummyHash
            String hash = user == null ? dummyHash : user.getPasswordHash();
            boolean matched = passwordEncoder.matches(dto.getPassword(), hash);
            if (!matched || user == null) {
                loginAttemptUtil.recordFailure(usernameKey, lease, authSecurityProperties);
                throw new BizException(ErrorCode.LOGIN_FAILED);
            }

            if (user.getEnabled() == null || user.getEnabled() != 1) {
                throw new BizException(ErrorCode.ACCOUNT_DISABLED);
            }

            loginAttemptUtil.recordSuccess(usernameKey, lease);
            lease.requireOwned();
            // 数据库原子加一，同时检查账号启用状态。
            if (authMapper.updateLoginInfo(user) != 1) throw new BizException(ErrorCode.LOGIN_FAILED);
            SysUser current = authMapper.findById(user.getId());
            if (current == null || !Integer.valueOf(1).equals(current.getEnabled()))
                throw new BizException(ErrorCode.ACCOUNT_DISABLED);
            // 校验旧密码期间发生改密时，禁止用重查得到的新版本签发令牌。
            if (current.getPasswordVersion() != user.getPasswordVersion())
                throw new BizException(ErrorCode.LOGIN_FAILED);
            return issueToken(current);
        }
    }

    @Override
    public LoginVO register(LoginDTO dto) {
        if (dto == null || dto.getUsername() == null || dto.getUsername().isBlank()) {
            throw new BizException(ErrorCode.USERNAME_REQUIRED);
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new BizException(ErrorCode.PASSWORD_REQUIRED);
        }
        String username = dto.getUsername().trim();
        if (username.length() > 50) {
            throw new BizException(ErrorCode.USERNAME_TOO_LONG);
        }
        String usernameKey = username.toLowerCase(Locale.ROOT);
        String ip = clientIp();

        // 1. IP 维度注册限流
        checkRegisterRateLimit(ip);

        // 2. 用户名互斥锁：同一个用户名同一时间只允许一个注册流程
        String lockKey = RedisKeyConstant.REGISTER_LOCK + usernameKey;
        RedisLockUtil.Lease lease = redisLockUtil.tryAcquireLease(lockKey, Duration.ofSeconds(15), 500);
        if (lease == null) throw new BizException(ErrorCode.REGISTERING);

        try (lease) {
            // 3. 验证码校验（一次性的，放在锁内避免并发重复消费）
            if (!captchaService.verify(dto.getCaptchaId(), dto.getCaptchaCode())) {
                throw new BizException(ErrorCode.CAPTCHA_INVALID);
            }

            // 4. 锁内查重，配合数据库唯一索引做最终兜底
            if (authMapper.findByUsername(username) != null) {
                throw new BizException(ErrorCode.USERNAME_EXISTS);
            }

            String nickname = dto.getNickname() == null || dto.getNickname().isBlank()
                    ? username : dto.getNickname().trim();
            SysUser user = new SysUser();
            user.setUsername(username);
            user.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
            user.setNickname(nickname);
            user.setEnabled(1);
            user.setCreatedAt(LocalDateTime.now());
            user.setLastLoginAt(LocalDateTime.now());
            user.setLoginCount(1);
            try {
                lease.requireOwned();
                authMapper.insert(user);
            } catch (DuplicateKeyException e) {
                throw new BizException(ErrorCode.USERNAME_EXISTS);
            }

            return issueToken(authMapper.findById(user.getId()));
        }
    }

    private void checkLoginRateLimit(String ip, String usernameKey) {
        int limit = authSecurityProperties.getLoginPerMinute();
        Duration window = Duration.ofMinutes(1);
        if (!redisRateLimiterUtil.allow(RedisKeyConstant.LOGIN_IP + ip, limit, window)) {
            throw new BizException(ErrorCode.LOGIN_RATE_LIMITED);
        }
        if (!redisRateLimiterUtil.allow(RedisKeyConstant.LOGIN_USER + usernameKey, limit, window)) {
            throw new BizException(ErrorCode.LOGIN_USER_RATE_LIMITED);
        }
    }

    private void checkRegisterRateLimit(String ip) {
        if (!redisRateLimiterUtil.allow(RedisKeyConstant.REGISTER_IP_MIN + ip,
                authSecurityProperties.getRegisterPerMinute(), Duration.ofMinutes(1))) {
            throw new BizException(ErrorCode.REGISTER_RATE_LIMITED);
        }
        if (!redisRateLimiterUtil.allow(RedisKeyConstant.REGISTER_IP_HOUR + ip,
                authSecurityProperties.getRegisterPerHour(), Duration.ofHours(1))) {
            throw new BizException(ErrorCode.REGISTER_QUOTA_EXCEEDED);
        }
    }

    private String clientIp() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return "unknown";
        }
        HttpServletRequest request = attributes.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    /**
     * 登录和注册共用：根据用户签发 jwt，组装成前端要的返回结构。
     */
    private LoginVO issueToken(SysUser user) {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getId());
        claims.put(JwtClaimsConstant.USERNAME, user.getUsername());
        claims.put(JwtClaimsConstant.ROLE, user.getRole());
        claims.put(JwtClaimsConstant.PASSWORD_VERSION, user.getPasswordVersion());
        String token = JwtUtil.createJWT(jwtProperties.getAdminSecretKey(),
                jwtProperties.getAdminTtl(), claims);
        return new LoginVO(token, jwtProperties.getAdminTokenName(),
                jwtProperties.getAdminTtl() / 1000, toUserVO(user));
    }

    /** {@inheritDoc} */
    @Override
    public void changePassword(ChangePasswordDTO dto) {
        Long userId = BaseContext.getCurrentId();
        Integer version = BaseContext.getPasswordVersion();
        if (userId == null || version == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        if (dto == null || dto.getCurrentPassword() == null || dto.getCurrentPassword().isBlank()) {
            throw new BizException(ErrorCode.CURRENT_PASSWORD_REQUIRED);
        }
        String next = dto.getNewPassword();
        PasswordUtil.validateNewPassword(next);
        if (dto.getCurrentPassword().equals(next)) throw new BizException(ErrorCode.PASSWORD_UNCHANGED);
        if (!redisRateLimiterUtil.allow(RedisKeyConstant.CHANGE_PASSWORD + userId,
                authSecurityProperties.getPasswordChangePerMinute(), PasswordConstant.CHANGE_WINDOW)) {
            throw new BizException(ErrorCode.PASSWORD_CHANGE_LIMITED);
        }
        SysUser account = authMapper.findById(userId);
        if (account == null || !Integer.valueOf(1).equals(account.getEnabled())
                || account.getPasswordVersion() != version) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!passwordEncoder.matches(dto.getCurrentPassword(), account.getPasswordHash())) {
            throw new BizException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
        }
        // 单条条件更新同时替换密码和版本。并发请求只有一个可以提交，不在哈希期间持有行锁。
        if (authMapper.changePassword(userId, version, passwordEncoder.encode(next)) != 1) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        chatConnections.closeOlderSessions(userId, version + 1);
    }

    /** 合并用户与营养目标，排除密码等敏感字段。 */
    private UserVO toUserVO(SysUser user) {
        UserNutritionTarget target = nutritionTargetMapper.findByUserId(user.getId());
        return UserVO.from(user, target);
    }

    @Override
    @Transactional(readOnly = true)
    public UserVO getCurrentUser() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        SysUser user = authMapper.findById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
        return toUserVO(user);
    }

    @Override
    @Transactional
    public UserVO updateAvatar(AvatarDTO dto) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        String url = dto == null ? null : dto.getAvatarUrl();
        String prefix = "https://" + aliOssProperties.getBucketName() + "." + aliOssProperties.getEndpoint() + "/";
        if (url == null || url.length() > 512 || !url.startsWith(prefix)
                || !url.substring(prefix.length()).matches("[0-9a-fA-F-]{36}\\.(jpg|jpeg|png|webp|gif)")) {
            throw new BizException(ErrorCode.AVATAR_URL_INVALID);
        }
        lockProfile(userId, dto.getProfileVersion());
        if (authMapper.updateAvatar(userId, url, dto.getProfileVersion()) != 1)
            throw new BizException(ErrorCode.PROFILE_CHANGED);
        return getCurrentUser();
    }

    @Override
    @Transactional
    public UserVO updateProfile(ProfileDTO dto) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        if (dto == null || dto.getHeightCm() == null || dto.getWeightKg() == null) {
            throw new BizException(ErrorCode.HEIGHT_WEIGHT_REQUIRED);
        }
        BigDecimal height = dto.getHeightCm();
        BigDecimal weight = dto.getWeightKg();
        if (height.compareTo(BigDecimal.valueOf(50)) < 0
                || height.compareTo(BigDecimal.valueOf(250)) > 0) {
            throw new BizException(ErrorCode.HEIGHT_RANGE);
        }
        if (weight.compareTo(BigDecimal.valueOf(20)) < 0
                || weight.compareTo(BigDecimal.valueOf(300)) > 0) {
            throw new BizException(ErrorCode.WEIGHT_RANGE);
        }
        Integer age = dto.getAge();
        if (age == null || age < 10 || age > 100) {
            throw new BizException(ErrorCode.AGE_RANGE);
        }
        String gender = requireCode(dto.getGender(), "性别", Set.of("MALE", "FEMALE"));

        SysUser user = lockProfile(userId, dto.getProfileVersion());
        user.setAge(age);
        user.setGender(gender);
        if (authMapper.updateProfile(user) != 1) throw new BizException(ErrorCode.PROFILE_CHANGED);

        int dailyCalories = calculateDailyCalories(height, weight, age, gender);
        int proteinNormal = (int) Math.round(weight.doubleValue() * 0.9);
        int proteinBulk = (int) Math.round(weight.doubleValue() * 1.8);
        int proteinCut = (int) Math.round(weight.doubleValue() * 2.0);
        proteinNormal = Math.max(30, Math.min(proteinNormal, 400));
        proteinBulk = Math.max(proteinNormal, Math.min(proteinBulk, 400));
        proteinCut = Math.max(proteinNormal, Math.min(proteinCut, 400));

        LocalDateTime now = LocalDateTime.now();
        UserNutritionTarget target = new UserNutritionTarget();
        target.setUserId(userId);
        target.setHeightCm(height.setScale(2, RoundingMode.HALF_UP));
        target.setWeightKg(weight.setScale(2, RoundingMode.HALF_UP));
        target.setDailyCalories(dailyCalories);
        target.setProteinNormal(proteinNormal);
        target.setProteinBulk(proteinBulk);
        target.setProteinCut(proteinCut);
        target.setCreatedAt(now);
        target.setUpdatedAt(now);
        nutritionTargetMapper.upsert(target);
        // 两张表同时提交，返回更新后的版本，失败则全部回滚。
        return getCurrentUser();
    }

    private SysUser lockProfile(Long userId, Integer version) {
        if (version == null) throw new BizException(ErrorCode.PROFILE_VERSION_REQUIRED);
        UserWriteLockUtil.lock(authMapper, userId);
        SysUser user = authMapper.findById(userId);
        if (user == null) throw new BizException(ErrorCode.ACCOUNT_NOT_FOUND);
        if (!Objects.equals(version, user.getProfileVersion())) throw new BizException(ErrorCode.PROFILE_CHANGED);
        return user;
    }

    /** 保存资料时顺带算好每日总消耗（Mifflin-St Jeor × 轻度活动） */
    private int calculateDailyCalories(BigDecimal height, BigDecimal weight, int age, String gender) {
        double bmr = 10 * weight.doubleValue() + 6.25 * height.doubleValue() - 5 * age
                + ("FEMALE".equals(gender) ? -161 : 5);
        int daily = (int) Math.round(bmr * 1.375);
        return Math.max(800, Math.min(daily, 10000));
    }

    private String requireCode(String value, String label, Set<String> allowed) {
        if (value == null || value.isBlank()) {
            throw new BizException(ErrorCode.PARAM_REQUIRED, label);
        }
        String code = value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(code)) {
            throw new BizException(ErrorCode.FIELD_INVALID, label);
        }
        return code;
    }
}
