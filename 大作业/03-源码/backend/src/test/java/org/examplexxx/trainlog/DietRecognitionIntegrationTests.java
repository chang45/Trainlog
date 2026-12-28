package org.examplexxx.trainlog;

import org.examplexxx.trainlog.config.RabbitMqConfig;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.*;
import org.examplexxx.trainlog.entity.*;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.*;
import org.examplexxx.trainlog.mq.*;
import org.examplexxx.trainlog.service.*;
import org.examplexxx.trainlog.service.impl.*;
import org.examplexxx.trainlog.task.DietRecognitionRecoveryTask;
import org.examplexxx.trainlog.vo.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.examplexxx.trainlog.constant.RecognitionStatusConstant.*;
import static org.examplexxx.trainlog.constant.RecognitionConstant.*;
import static org.junit.jupiter.api.Assertions.*;

/** 仅使用专用空测试库，不启动生产队列监听器，不调用真实 AI。 */
@EnabledIfEnvironmentVariable(named = "TRAINLOG_MQ_TEST_DB", matches = "trainlog_mq_test_[a-z0-9_]+")
class DietRecognitionIntegrationTests {
    private static final long USER = 1L;
    private static final LocalDate DAY = LocalDate.of(2026, 1, 1);
    private static final String SOURCE = "https://example.invalid/meal.jpg";
    private static final DietRecognitionVO RESULT = new DietRecognitionVO("米饭", 150, null, null, null, null);
    private static SqlSessionTemplate sql;
    private static DietRecognitionTaskMapper tasks;
    private static DietRecordMapper records;
    private static DietRecognitionTaskService service;
    private static DietRecognitionLeaseManager leaseManager;
    private static boolean failAfterInsert;

    @BeforeAll
    static void initialize() throws Exception {
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:3306/" + System.getenv("TRAINLOG_MQ_TEST_DB")
                + "?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=UTF-8",
                System.getenv("TRAINLOG_DATASOURCE_USERNAME"), System.getenv("TRAINLOG_DATASOURCE_PASSWORD"));
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(db);
        var config = new org.apache.ibatis.session.Configuration();
        config.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(config);
        factory.setMapperLocations(new ClassPathResource("mapper/DietRecognitionTaskMapper.xml"),
                new ClassPathResource("mapper/DietRecordMapper.xml"), new ClassPathResource("mapper/AuthMapper.xml"), new ClassPathResource("RecognitionTestMapper.xml"));
        sql = new SqlSessionTemplate(factory.getObject());
        tasks = sql.getMapper(DietRecognitionTaskMapper.class);
        leaseManager = new DietRecognitionLeaseManager(tasks, Executors.newScheduledThreadPool(1));
        records = sql.getMapper(DietRecordMapper.class);
        var diet = new DietServiceImpl(records) {
            @Override
            public DietRecordVO createForUser(Long userId, DietRecordDTO dto, String id) {
                var saved = super.createForUser(userId, dto, id);
                if (failAfterInsert) throw new IllegalStateException("模拟写记录后中断");
                return saved;
            }
        };
        var tx = new TransactionInterceptor();
        tx.setTransactionManager(new DataSourceTransactionManager(db));
        tx.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        var limiter = org.mockito.Mockito.mock(org.examplexxx.trainlog.utils.RedisRateLimiterUtil.class);
        org.mockito.Mockito.when(limiter.allow(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.any())).thenReturn(true);
        ProxyFactory proxy = new ProxyFactory(new DietRecognitionTaskServiceImpl(tasks, diet, sql.getMapper(AuthMapper.class), limiter));
        proxy.addAdvice(tx);
        service = (DietRecognitionTaskService) proxy.getProxy();
    }

    @BeforeEach
    void setUp() {
        failAfterInsert = false;
        BaseContext.setCurrentId(USER);
    }

    @AfterAll
    static void shutdownLeases() {
        leaseManager.shutdown();
    }

    @AfterEach
    void clean() {
        BaseContext.clear();
        sql.delete("fixture.cleanRecords");
        sql.delete("fixture.cleanTasks");
    }

    private String submit() {
        DietRecognitionDTO dto = new DietRecognitionDTO();
        dto.setRequestId(UUID.randomUUID().toString());
        dto.setMealType("LUNCH");
        dto.setEatenDate(DAY);
        dto.setImageUrl(SOURCE);
        return new DietRecognitionProducer(null, tasks, service).submit(dto);
    }

    private DietRecognitionMessageDTO reserve(String id) {
        DietRecognitionMessageDTO message = new DietRecognitionMessageDTO();
        message.setTaskId(id);
        message.setDeliveryId(UUID.randomUUID().toString());
        assertEquals(1, tasks.reserve(id, message.getDeliveryId(), 60, MAX_ATTEMPTS));
        return message;
    }

    @Test
    void concurrentRedeliveryClaimsOnceAndUniqueIndexGuardsWrites() throws Exception {
        String id = submit();
        var message = reserve(id);
        var calls = new AtomicInteger();
        var consumer = new DietRecognitionConsumer(tasks, req -> {
            calls.incrementAndGet();
            assertEquals(SOURCE, req.getImageUrl());
            return RESULT;
        }, service, leaseManager);
        var pool = Executors.newFixedThreadPool(8);
        try {
            var start = new CyclicBarrier(8);
            var futures = new java.util.ArrayList<Future<?>>();
            for (int i = 0; i < 8; i++) {
                futures.add(pool.submit(() -> { start.await(10, TimeUnit.SECONDS); consumer.handle(message); return null; }));
            }
            for (var f : futures) f.get(20, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        consumer.handle(message);
        assertEquals(1, calls.get());
        assertEquals(SUCCESS, service.get(id).getStatus());
        assertTrue(tasks.readParts(id).isEmpty());
        var saved = records.findByUserAndDate(USER, DAY);
        assertEquals(1, saved.size());
        assertEquals(service.get(id).getRecordId(), saved.get(0).getId());
        assertThrows(DuplicateKeyException.class, () -> records.insert(saved.get(0)));
        saved.get(0).setRecognitionTaskId(null);
        records.insert(saved.get(0));
        records.insert(saved.get(0));
        assertEquals(3, records.findByUserAndDate(USER, DAY).size());
    }

    @Test
    void rollbackBetweenWritesAndRetrySameTask() {
        String id = submit();
        var consumer = new DietRecognitionConsumer(tasks, req -> RESULT, service, leaseManager);
        failAfterInsert = true;
        consumer.handle(reserve(id));
        assertTrue(records.findByUserAndDate(USER, DAY).isEmpty());
        assertNull(service.get(id).getRecordId());
        assertEquals(PENDING, service.get(id).getStatus());
        assertEquals(SOURCE, tasks.readParts(id).get(0));
        assertFalse(tasks.dueTasks(10).contains(id));
        sql.update("fixture.due", id);
        failAfterInsert = false;
        consumer.handle(reserve(id));
        assertEquals(SUCCESS, service.get(id).getStatus());
        assertEquals(1, records.findByUserAndDate(USER, DAY).size());
    }

    @Test
    void expiredWorkerAndOldPublishCallbacksCannotOverwriteNewOwner() {
        String id = submit();
        var old = reserve(id);
        assertEquals(1, tasks.claim(id, old.getDeliveryId(), -1));
        var scanner = new DietRecognitionRecoveryTask(tasks, service, null);
        scanner.recover();
        assertEquals(PENDING, service.get(id).getStatus());
        sql.update("fixture.due", id);
        var fresh = reserve(id);
        assertFalse(service.fail(old.getDeliveryId(), QUEUED, ErrorCode.RECOGNITION_PUBLISH_FAILED, false));
        assertEquals(1, tasks.claim(id, fresh.getDeliveryId(), 60));
        assertFalse(service.fail(fresh.getDeliveryId(), QUEUED, ErrorCode.RECOGNITION_PUBLISH_FAILED, false));
        service.complete(id, old.getDeliveryId(), RESULT);
        assertTrue(records.findByUserAndDate(USER, DAY).isEmpty());
        service.complete(id, fresh.getDeliveryId(), RESULT);
        new DietRecognitionDlqConsumer(tasks, service).handle(old);
        assertEquals(SUCCESS, service.get(id).getStatus());
    }

    @Test
    void activeLeasePreventsTimeoutAndStaleDeliveryCannotRenew() {
        String id = submit();
        var message = reserve(id);
        assertEquals(1, tasks.claim(id, message.getDeliveryId(), 60));
        assertEquals(1, tasks.renewProcessing(id, message.getDeliveryId(), PROCESSING_TIMEOUT_SECONDS));
        assertEquals(0, tasks.renewProcessing(id, UUID.randomUUID().toString(), PROCESSING_TIMEOUT_SECONDS));
        new DietRecognitionRecoveryTask(tasks, service, null).recover();
        assertEquals(PROCESSING, service.get(id).getStatus());
        service.complete(id, message.getDeliveryId(), RESULT);
        assertEquals(0, tasks.renewProcessing(id, message.getDeliveryId(), PROCESSING_TIMEOUT_SECONDS));
        assertEquals(SUCCESS, service.get(id).getStatus());
    }

    @Test
    void attemptsStopAndOnlyAdminCanReplayOnce() {
        String id = submit();
        var consumer = new DietRecognitionConsumer(tasks, req -> {throw new IllegalStateException();}, service, leaseManager);
        for (int n = 1; n < MAX_ATTEMPTS; n++) {
            consumer.handle(reserve(id));
            assertEquals(PENDING, service.get(id).getStatus());
            sql.update("fixture.due", id);
        }
        var last = reserve(id);
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.handle(last));
        assertEquals(FAILED, service.get(id).getStatus());
        new DietRecognitionDlqConsumer(tasks, service).handle(last);
        assertEquals(0, tasks.reserve(id, UUID.randomUUID().toString(), 60, MAX_ATTEMPTS));
        BaseContext.setRole(UserRoleConstant.USER);
        assertThrows(BizException.class, () -> service.replay(id, 0));
        assertThrows(BizException.class, () -> service.failures(1));
        BaseContext.setRole(UserRoleConstant.ADMIN);
        var failure = service.failures(1).getItems().get(0);
        assertTrue(failure.isRetryable());
        assertNotNull(failure.getDlqReceivedAt());
        service.replay(id, 0);
        assertThrows(BizException.class, () -> service.replay(id, 0));
        var fresh = reserve(id);
        new DietRecognitionDlqConsumer(tasks, service).handle(last);
        assertEquals(QUEUED, service.get(id).getStatus());
        new DietRecognitionConsumer(tasks, req -> RESULT, service, leaseManager).handle(fresh);
        assertEquals(SUCCESS, service.get(id).getStatus());
        assertEquals(1, records.findByUserAndDate(USER, DAY).size());
        assertThrows(BizException.class, () -> service.replay(id, 1));
    }

    @Test
    void databaseRecoversUnpublishedTaskAndBoundedQueueTimeout() {
        String id = submit();
        assertTrue(tasks.dueTasks(10).contains(id));
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            sql.update("fixture.due", id);
            assertEquals(1, tasks.reserve(id, UUID.randomUUID().toString(), -1, MAX_ATTEMPTS));
            new DietRecognitionRecoveryTask(tasks, service, null).recover();
        }
        assertEquals(FAILED, service.get(id).getStatus());
        assertEquals(MAX_ATTEMPTS, service.get(id).getAttemptCount());
        assertEquals(ErrorCode.RECOGNITION_QUEUE_TIMEOUT.getMessage(), service.get(id).getErrorMessage());
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "TRAINLOG_MQ_TEST_BROKER", matches = "true")
    void brokerRejectsIntoExclusiveDeadLetterQueue() {
        var connection = new CachingConnectionFactory("127.0.0.1", 5672);
        try {
            RabbitTemplate template = new RabbitTemplate(connection);
            template.setMessageConverter(new RabbitMqConfig().rabbitMessageConverter());
            String id = submit();
            for (int n = 1; n < MAX_ATTEMPTS; n++) {
                var attempt = reserve(id);
                assertTrue(tasks.fail(attempt.getDeliveryId(), QUEUED, "test", MAX_ATTEMPTS, 0, false) == 1);
            }
            var last = reserve(id);
            var consumer = new DietRecognitionConsumer(tasks, req -> { throw new IllegalStateException(); }, service, leaseManager);
            template.execute(channel -> {
                String dead = channel.queueDeclare().getQueue();
                String work = channel.queueDeclare("", false, true, true, Map.of(
                        "x-dead-letter-exchange", "", "x-dead-letter-routing-key", dead)).getQueue();
                template.convertAndSend(work, last);
                var delivery = channel.basicGet(work, false);
                assertNotNull(delivery);
                var converted = (DietRecognitionMessageDTO) template.getMessageConverter()
                        .fromMessage(new Message(delivery.getBody(), new org.springframework.amqp.rabbit.support.DefaultMessagePropertiesConverter()
                                .toMessageProperties(delivery.getProps(), delivery.getEnvelope(), "UTF-8")));
                assertEquals(id, converted.getTaskId());
                assertThrows(AmqpRejectAndDontRequeueException.class, () -> consumer.handle(converted));
                channel.basicReject(delivery.getEnvelope().getDeliveryTag(), false);
                var actual = (DietRecognitionMessageDTO) template.receiveAndConvert(dead, 5000);
                assertNotNull(actual);
                new DietRecognitionDlqConsumer(tasks, service).handle(actual);
                assertNotNull(tasks.findByTaskId(id).getDlqReceivedAt());
                return null;
            });
        } finally {
            connection.destroy();
        }
    }
}
