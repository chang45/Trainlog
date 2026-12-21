package org.examplexxx.trainlog.utils;

import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.properties.AuthSecurityProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/** 失败计数、封禁和成功清理均校验租约 token，在 Redis 中原子执行。 */
@Component
public class LoginAttemptUtil {
    private static final DefaultRedisScript<Long> CHECK = new DefaultRedisScript<>(
            "if redis.call('get',KEYS[1]) ~= ARGV[1] then return -1 end " +
            "if redis.call('exists',KEYS[2]) == 1 then return -2 end return 1", Long.class);
    private static final DefaultRedisScript<Long> FAIL = new DefaultRedisScript<>(
            "if redis.call('get',KEYS[1]) ~= ARGV[1] then return -1 end " +
            "if redis.call('exists',KEYS[2]) == 1 then return -2 end " +
            "local n=redis.call('incr',KEYS[3]); if n==1 then redis.call('pexpire',KEYS[3],ARGV[2]) end " +
            "if n>=tonumber(ARGV[3]) then redis.call('set',KEYS[2],'1','PX',ARGV[4]); redis.call('del',KEYS[3]); return -2 end return n", Long.class);
    private static final DefaultRedisScript<Long> SUCCESS = new DefaultRedisScript<>(
            "if redis.call('get',KEYS[1]) ~= ARGV[1] then return -1 end " +
            "if redis.call('exists',KEYS[2]) == 1 then return -2 end redis.call('del',KEYS[3]); return 1", Long.class);
    private final StringRedisTemplate redis;
    public LoginAttemptUtil(StringRedisTemplate redis) { this.redis = redis; }

    private List<String> keys(String username, RedisLockUtil.Lease lease) {
        return List.of(lease.key(), RedisKeyConstant.LOGIN_BLOCK + username, RedisKeyConstant.LOGIN_FAIL + username);
    }
    public void checkAvailable(String username, RedisLockUtil.Lease lease) {
        check(redis.execute(CHECK, keys(username, lease), lease.token()));
    }
    public void recordFailure(String username, RedisLockUtil.Lease lease, AuthSecurityProperties p) {
        check(redis.execute(FAIL, keys(username, lease), lease.token(),
                String.valueOf(p.getFailureWindowSeconds() * 1000L), String.valueOf(p.getMaxFailures()),
                String.valueOf(p.getLockSeconds() * 1000L)));
    }
    public void recordSuccess(String username, RedisLockUtil.Lease lease) {
        check(redis.execute(SUCCESS, keys(username, lease), lease.token()));
    }
    private void check(Long result) {
        if (result == null || result == -1L) throw new BizException(ErrorCode.CONCURRENT_OPERATION);
        if (result == -2L) throw new BizException(ErrorCode.ACCOUNT_LOCKED);
    }
}
