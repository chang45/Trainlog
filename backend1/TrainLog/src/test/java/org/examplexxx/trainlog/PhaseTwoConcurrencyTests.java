package org.examplexxx.trainlog;

import jakarta.websocket.RemoteEndpoint;
import jakarta.websocket.SendHandler;
import jakarta.websocket.SendResult;
import jakarta.websocket.Session;
import org.examplexxx.trainlog.entity.OperationLog;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.OperationLogMapper;
import org.examplexxx.trainlog.service.impl.OperationLogServiceImpl;
import org.examplexxx.trainlog.websocket.ChatConnectionRegistry;
import org.examplexxx.trainlog.utils.*;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.constant.JwtClaimsConstant;
import org.examplexxx.trainlog.properties.AuthSecurityProperties;
import org.examplexxx.trainlog.result.Result;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.*;
import java.util.concurrent.*;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PhaseTwoConcurrencyTests {
    Session session(String id) {
        Session s = mock(Session.class);
        when(s.getId()).thenReturn(id); when(s.isOpen()).thenReturn(true);
        RemoteEndpoint.Async remote = mock(RemoteEndpoint.Async.class);
        when(s.getAsyncRemote()).thenReturn(remote);
        when(s.getUserProperties()).thenReturn(new HashMap<>());
        return s;
    }
    @Test void passwordChangeClosesOnlyOlderConnectionsOfThatAccount() throws Exception {
        ChatConnectionRegistry registry = new ChatConnectionRegistry();
        Session old = session("old"), fresh = session("fresh"), other = session("other");
        old.getUserProperties().put(JwtClaimsConstant.PASSWORD_VERSION, 0);
        fresh.getUserProperties().put(JwtClaimsConstant.PASSWORD_VERSION, 1);
        assertTrue(registry.register(1L, old));
        assertTrue(registry.register(1L, fresh));
        assertTrue(registry.register(2L, other));
        registry.closeOlderSessions(1L, 1);
        verify(old).close(any(jakarta.websocket.CloseReason.class));
        verify(fresh, never()).close(any(jakarta.websocket.CloseReason.class));
        verify(other, never()).close(any(jakarta.websocket.CloseReason.class));
        registry.broadcast(1L, "after");
        verify(old.getAsyncRemote(), never()).sendText(anyString(), any(SendHandler.class));
        verify(fresh.getAsyncRemote()).sendText(eq("after"), any(SendHandler.class));
    }

    @Test void multipleDevicesReceiveAndEachConnectionSerializesSends() {
        ChatConnectionRegistry registry = new ChatConnectionRegistry();
        Session one = session("one"), two = session("two");
        assertTrue(registry.register(1L, one)); assertTrue(registry.register(1L, two));
        var handlers = new ArrayList<SendHandler>();
        RemoteEndpoint.Async remote = one.getAsyncRemote();
        doAnswer(i -> { handlers.add(i.getArgument(1)); return null; }).when(remote).sendText(anyString(), any(SendHandler.class));
        registry.broadcast(1L, "a"); registry.broadcast(1L, "b");
        verify(one.getAsyncRemote()).sendText(eq("a"), any(SendHandler.class));
        verify(one.getAsyncRemote(), never()).sendText(eq("b"), any(SendHandler.class));
        verify(two.getAsyncRemote()).sendText(eq("a"), any(SendHandler.class));
        handlers.get(0).onResult(new SendResult());
        verify(one.getAsyncRemote()).sendText(eq("b"), any(SendHandler.class));
        registry.remove(1L, one);
        registry.broadcast(1L, "c");
        verify(one.getAsyncRemote(), never()).sendText(eq("c"), any(SendHandler.class));
    }
    @Test void slowConnectionIsClosedWithoutBlockingOtherConnections() throws Exception {
        ChatConnectionRegistry registry = new ChatConnectionRegistry();
        Session slow = session("slow"), fast = session("fast");
        RemoteEndpoint.Async remote = fast.getAsyncRemote();
        doAnswer(i -> { ((SendHandler)i.getArgument(1)).onResult(new SendResult()); return null; })
                .when(remote).sendText(anyString(), any(SendHandler.class));
        registry.register(2L, slow); registry.register(2L, fast);
        for (int i = 0; i < 102; i++) registry.broadcast(2L, "message-" + i);
        verify(slow).close(any(jakarta.websocket.CloseReason.class));
        verify(fast.getAsyncRemote(), times(102)).sendText(anyString(), any(SendHandler.class));
    }
    @Test void logOverloadAndWriteFailureAreCounted() throws Exception {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1); executor.setMaxPoolSize(1); executor.setQueueCapacity(1); executor.initialize();
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        OperationLogMapper mapper = mock(OperationLogMapper.class);
        doAnswer(i -> { entered.countDown(); release.await(5, TimeUnit.SECONDS); throw new IllegalStateException("fixture"); }).when(mapper).insert(any());
        OperationLogServiceImpl logs = new OperationLogServiceImpl(mapper, executor);
        try {
            logs.saveAsync(new OperationLog());
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            logs.saveAsync(new OperationLog()); logs.saveAsync(new OperationLog());
            assertEquals(1, logs.metrics().rejected()); assertEquals(1, logs.metrics().queued());
            release.countDown();
            long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (logs.metrics().writeFailed() < 2 && System.nanoTime() < until) Thread.sleep(10);
            assertEquals(2, logs.metrics().writeFailed()); assertEquals(3, logs.metrics().submitted());
        } finally { release.countDown(); executor.shutdown(); }
    }
    @Test
    @EnabledIfEnvironmentVariable(named="TRAINLOG_REDIS_TEST",matches="true")
    void realRedisLeaseAndIdempotencyAndAccountLock() throws Throwable {
        String host = System.getenv().getOrDefault("TRAINLOG_REDIS_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("TRAINLOG_REDIS_PORT", "6379"));
        RedisStandaloneConfiguration conf = new RedisStandaloneConfiguration(host, port);
        conf.setDatabase(Integer.parseInt(System.getenv().getOrDefault("TRAINLOG_REDIS_DATABASE", "0")));
        LettuceConnectionFactory factory = new LettuceConnectionFactory(conf);
        factory.afterPropertiesSet();
        StringRedisTemplate redis = new StringRedisTemplate(factory);
        RedisLockUtil locks = new RedisLockUtil(redis);
        String unique = "test-" + UUID.randomUUID();
        String lockKey = "test:lease:" + unique;
        String accountKey = RedisKeyConstant.LOGIN_LOCK + unique;
        try {
            try (var lease = locks.tryAcquireLease(lockKey, Duration.ofMillis(600), 0)) {
                assertNotNull(lease);
                Thread.sleep(1450);
                lease.requireOwned();
                assertNull(locks.tryAcquireLease(lockKey, Duration.ofSeconds(1), 0));
                redis.opsForValue().set(lockKey, "new-owner", Duration.ofSeconds(10));
                assertThrows(BizException.class, lease::requireOwned);
            }
            assertEquals("new-owner", redis.opsForValue().get(lockKey));
            LoginAttemptUtil attempts = new LoginAttemptUtil(redis);
            AuthSecurityProperties properties = new AuthSecurityProperties();
            properties.setMaxFailures(2);
            try (var lease = locks.tryAcquireLease(accountKey, Duration.ofSeconds(10), 0)) {
                attempts.recordFailure(unique, lease, properties);
                assertThrows(BizException.class, () -> attempts.recordFailure(unique, lease, properties));
                assertThrows(BizException.class, () -> attempts.recordSuccess(unique, lease));
                assertTrue(redis.hasKey(RedisKeyConstant.LOGIN_BLOCK + unique));
            }
            var guard = new RequestIdempotencyUtil(locks, redis);
            CountDownLatch running = new CountDownLatch(1), finish = new CountDownLatch(1);
            ExecutorService worker = Executors.newSingleThreadExecutor();
            try {
                var task = worker.submit(() -> {
                    try { return guard.execute(unique, "parallel-1", "same-body", () -> {
                        running.countDown(); assertTrue(finish.await(5, TimeUnit.SECONDS)); return Result.success("ok");
                    }); } catch (Throwable t) { throw new RuntimeException(t); }
                });
                assertTrue(running.await(5, TimeUnit.SECONDS));
                assertThrows(BizException.class, () -> guard.execute(unique, "parallel-2", "same-body", () -> fail("concurrent replay")));
                finish.countDown(); task.get(5, TimeUnit.SECONDS);
            } finally { finish.countDown(); worker.shutdownNow(); }
            assertEquals(0, ((Result<?>)guard.execute(unique, "request", "body", () -> Result.success("ok"))).getCode());
            assertThrows(BizException.class, () -> guard.execute(unique, "request", "body", () -> fail("replayed")));
            assertThrows(IllegalStateException.class, () -> guard.execute(unique, "retry", "body", () -> { throw new IllegalStateException(); }));
            assertEquals(0, ((Result<?>)guard.execute(unique, "retry", "body", () -> Result.success("ok"))).getCode());
        } finally {
            redis.delete(List.of(lockKey, accountKey, RedisKeyConstant.LOGIN_BLOCK + unique, RedisKeyConstant.LOGIN_FAIL + unique,
                  "trainlog:request:id:" + RequestIdempotencyUtil.hash(unique+"|parallel-1")+":done",
                  "trainlog:request:id:" + RequestIdempotencyUtil.hash(unique+"|request")+":done",
                  "trainlog:request:id:" + RequestIdempotencyUtil.hash(unique+"|retry")+":done"));
            locks.shutdown(); factory.destroy();
        }
    }
}
