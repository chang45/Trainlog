package org.examplexxx.trainlog.utils;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Redis 租约锁：原子获取、所有权检查、续租和安全释放。 */
@Component
@Slf4j
public class RedisLockUtil {
    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);
    private static final DefaultRedisScript<Long> RENEW = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('pexpire', KEYS[1], ARGV[2]) else return 0 end", Long.class);
    private static final DefaultRedisScript<Long> OWNED = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return 1 else return 0 end", Long.class);
    private static final long POLL_MILLIS = 50L;
    private final StringRedisTemplate redisTemplate;
    private final ScheduledThreadPoolExecutor heartbeat = new ScheduledThreadPoolExecutor(2, runnable -> {
        Thread thread = new Thread(runnable, "redis-lease-renew");
        thread.setDaemon(true);
        return thread;
    });

    public RedisLockUtil(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        heartbeat.setRemoveOnCancelPolicy(true);
    }

    public String tryLock(String key, Duration ttl, long waitMillis) {
        String token = UUID.randomUUID().toString();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(0, waitMillis));
        do {
            if (Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, token, ttl))) return token;
            if (System.nanoTime() >= deadline) return null;
            try { Thread.sleep(POLL_MILLIS); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); return null; }
        } while (true);
    }

    public void unlock(String key, String token) {
        if (token != null) redisTemplate.execute(UNLOCK, List.of(key), token);
    }

    public Lease tryAcquireLease(String key, Duration ttl, long waitMillis) {
        String token = tryLock(key, ttl, waitMillis);
        if (token == null) return null;
        Lease lease = new Lease(key, token, ttl);
        try {
            long interval = Math.max(1, ttl.toMillis() / 3);
            lease.renewal = heartbeat.scheduleWithFixedDelay(lease::renew, interval, interval, TimeUnit.MILLISECONDS);
            return lease;
        } catch (RuntimeException e) {
            lease.close();
            throw e;
        }
    }

    public final class Lease implements AutoCloseable {
        private final String key, token;
        private final Duration ttl;
        private final AtomicBoolean lost = new AtomicBoolean(false);
        private final AtomicBoolean closed = new AtomicBoolean(false);
        private volatile ScheduledFuture<?> renewal;
        private Lease(String key, String token, Duration ttl) { this.key = key; this.token = token; this.ttl = ttl; }
        public String key() { return key; }
        public String token() { return token; }
        private void renew() {
            if (closed.get() || lost.get()) return;
            try {
                if (!Long.valueOf(1).equals(redisTemplate.execute(RENEW, List.of(key), token, String.valueOf(ttl.toMillis()))))
                    lost.set(true);
            } catch (RuntimeException e) {
                lost.set(true);
                log.warn("Redis 租约续期失败：{}", e.getClass().getSimpleName());
            }
        }
        public void requireOwned() {
            if (closed.get() || lost.get() || !Long.valueOf(1).equals(redisTemplate.execute(OWNED, List.of(key), token)))
                throw new BizException(ErrorCode.CONCURRENT_OPERATION);
        }
        @Override public void close() {
            if (!closed.compareAndSet(false, true)) return;
            if (renewal != null) renewal.cancel(false);
            try { unlock(key, token); }
            catch (RuntimeException e) { log.warn("Redis 租约释放失败，等待自然过期：{}", e.getClass().getSimpleName()); }
        }
    }

    @PreDestroy public void shutdown() { heartbeat.shutdownNow(); }
}
