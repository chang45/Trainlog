package org.examplexxx.trainlog.utils;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import static org.examplexxx.trainlog.constant.RequestConcurrencyConstant.*;

@Component
@Slf4j
public class RequestIdempotencyUtil {
    private static final DefaultRedisScript<Long> COMPLETE = new DefaultRedisScript<>(
            "if redis.call('get',KEYS[1]) == ARGV[1] then redis.call('set',KEYS[2],'1','PX',ARGV[2]); return 1 end return 0", Long.class);
    private final RedisLockUtil locks;
    private final StringRedisTemplate redis;
    public RequestIdempotencyUtil(RedisLockUtil locks, StringRedisTemplate redis) { this.locks = locks; this.redis = redis; }
    @FunctionalInterface public interface Action { Object run() throws Throwable; }
    public Object execute(String scope, String requestId, String fingerprint, Action action) throws Throwable {
        if (requestId != null && !requestId.matches(ID_PATTERN)) throw new BizException(ErrorCode.REQUEST_ID_INVALID);
        String idKey = requestId == null ? null : PREFIX + "id:" + hash(scope + "|" + requestId);
        String payloadKey = fingerprint == null ? null : PREFIX + "body:" + hash(scope + "|" + fingerprint);
        try (RedisLockUtil.Lease id = acquire(idKey); RedisLockUtil.Lease body = acquire(payloadKey)) {
            if (id != null && Boolean.TRUE.equals(redis.hasKey(idKey + ":done")))
                throw new BizException(ErrorCode.DUPLICATE_SUBMISSION);
            if (id != null) id.requireOwned();
            if (body != null) body.requireOwned();
            Object result = action.run();
            if (id != null && result instanceof Result<?> response && response.getCode() == 0) {
                try {
                    Long completed = redis.execute(COMPLETE, List.of(idKey, idKey + ":done"), id.token(), String.valueOf(COMPLETED_TTL.toMillis()));
                    if (!Long.valueOf(1).equals(completed)) log.warn("Request completed after lease loss");
                } catch (RuntimeException e) { log.warn("Request completion cache failed: {}", e.getClass().getSimpleName()); }
            }
            return result;
        }
    }
    private RedisLockUtil.Lease acquire(String key) {
        if (key == null) return null;
        RedisLockUtil.Lease lease = locks.tryAcquireLease(key, LEASE, 0);
        if (lease == null) throw new BizException(ErrorCode.DUPLICATE_SUBMISSION);
        return lease;
    }
    public static String hash(String text) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
