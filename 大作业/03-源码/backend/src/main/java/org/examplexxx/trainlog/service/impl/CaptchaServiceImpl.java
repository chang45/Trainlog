package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.properties.CaptchaProperties;
import org.examplexxx.trainlog.service.CaptchaService;
import org.examplexxx.trainlog.utils.CaptchaUtil;
import org.examplexxx.trainlog.vo.CaptchaVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 验证码存 Redis：多实例部署时，A 实例生成的验证码也能在 B 实例校验。
 */
@Service
public class CaptchaServiceImpl implements CaptchaService {

    private static final Logger log = LoggerFactory.getLogger(CaptchaServiceImpl.class);
    private static final String KEY_PREFIX = org.examplexxx.trainlog.constant.RedisKeyConstant.CAPTCHA;
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    /** 原子 GET + DEL，保证验证码只能使用一次 */
    private static final DefaultRedisScript<String> GET_AND_DELETE = new DefaultRedisScript<>(
            "local v = redis.call('get', KEYS[1]); "
                    + "if v then redis.call('del', KEYS[1]) end; "
                    + "return v",
            String.class);

    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redisTemplate;
    private final CaptchaProperties properties;
    private final Duration ttl;

    public CaptchaServiceImpl(StringRedisTemplate redisTemplate, CaptchaProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.ttl = Duration.ofSeconds(properties.getTtlSeconds());
    }

    @Override
    public CaptchaVO create() {
        String code = randomCode();
        String id = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(KEY_PREFIX + id, code, ttl);
        if (properties.isLogCode()) {
            // 日志里不能出现验证码明文，否则看日志就能绕过验证码
        log.debug("[验证码] 已生成 captchaId={}", id);
        }
        String image = CaptchaUtil.render(code, properties.getWidth(), properties.getHeight());
        return new CaptchaVO(id, image, (int) ttl.toSeconds());
    }

    @Override
    public boolean verify(String captchaId, String code) {
        if (captchaId == null || code == null) {
            return false;
        }
        String saved = redisTemplate.execute(GET_AND_DELETE,
                List.of(KEY_PREFIX + captchaId.trim()));
        return saved != null && saved.equalsIgnoreCase(code.trim());
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(properties.getLength());
        for (int i = 0; i < properties.getLength(); i++) {
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return sb.toString();
    }
}
