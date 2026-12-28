package org.examplexxx.trainlog.utils;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * 基于 Redis 的固定窗口限流/计数。
 */
@Component
public class RedisRateLimiterUtil {

    /** 原子 INCR + 第一次设置过期时间 */
    private static final DefaultRedisScript<Long> INCR_SCRIPT = new DefaultRedisScript<>(
            "local c = redis.call('incr', KEYS[1]); "
                    + "if c == 1 then redis.call('pexpire', KEYS[1], ARGV[1]) end; "
                    + "return c",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    public RedisRateLimiterUtil(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * 当前窗口内是否还允许一次请求。
     */
    public boolean allow(String key, int limit, Duration window) {
        Long count = redisTemplate.execute(INCR_SCRIPT, List.of(key),
                String.valueOf(window.toMillis()));
        return count != null && count <= limit;
    }

    /**
     * 计数 +1，并返回当前值。
     */
    public long increment(String key, Duration ttl) {
        Long count = redisTemplate.execute(INCR_SCRIPT, List.of(key),
                String.valueOf(ttl.toMillis()));
        return count == null ? 0 : count;
    }

    public long get(String key) {
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return 0;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public void delete(String key) {
        redisTemplate.delete(key);
    }
}
