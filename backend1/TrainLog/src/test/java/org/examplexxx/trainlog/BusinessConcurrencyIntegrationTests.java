package org.examplexxx.trainlog;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.*;
import org.examplexxx.trainlog.entity.*;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.*;
import org.examplexxx.trainlog.mq.DietRecognitionProducer;
import org.examplexxx.trainlog.properties.ArkProperties;
import org.examplexxx.trainlog.service.*;
import org.examplexxx.trainlog.service.impl.*;
import org.examplexxx.trainlog.utils.RedisRateLimiterUtil;
import org.examplexxx.trainlog.vo.AssistantChatResultVO;
import org.examplexxx.trainlog.vo.TrainingProgramVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** 真实 MySQL 多连接并发回归，仅限专用测试库；不启动生产消费者、不调用外部 AI。 */
@EnabledIfEnvironmentVariable(named = "TRAINLOG_CONCURRENCY_TEST_DB", matches = "trainlog_concurrency_test_[a-z0-9_]+")
class BusinessConcurrencyIntegrationTests {
    private static SqlSessionTemplate sql;
    private static DataSourceTransactionManager tm;
    private static AuthMapper users;
    private static FriendService friends;
    private static TrainingProgramService programs;
    private static CoachService coaches;
    private static DietRecognitionTaskMapper recognitionTasks;
    private static DietRecognitionProducer producer;
    private static AssistantMessageMapper messages;


    @Test
    void chatReplayIsPersistedOnceAndReadCursorDoesNotConsumeNewerMessages() throws Exception {
        var a = user("USER");
        var b = user("USER");
        race(as(a, () -> { friends.sendRequest(b.getId()); return true; }),
                as(b, () -> { friends.sendRequest(a.getId()); return true; }));
        var mapper = sql.getMapper(ChatMessageMapper.class);
        var events = mock(org.springframework.context.ApplicationEventPublisher.class);
        var chat = transactionProxy(new ChatServiceImpl(mapper, sql.getMapper(UserFriendMapper.class), users, events), ChatService.class);
        ChatSendDTO dto = new ChatSendDTO();
        dto.setToUserId(b.getId()); dto.setContent("fixture"); dto.setClientMessageId("same-client-id");
        var outcomes = race(as(a, () -> chat.send(dto)), as(a, () -> chat.send(dto)), as(a, () -> chat.send(dto)),
                as(a, () -> chat.send(dto)), as(a, () -> chat.send(dto)), as(a, () -> chat.send(dto)));
        assertEquals(6, success(outcomes));
        var first = (org.examplexxx.trainlog.vo.ChatMessageVO) outcomes.get(0).value();
        for (var outcome : outcomes) assertEquals(first.getId(), ((org.examplexxx.trainlog.vo.ChatMessageVO) outcome.value()).getId());
        verify(events, times(1)).publishEvent(any(org.examplexxx.trainlog.websocket.ChatCommittedEvent.class));
        dto.setContent("changed");
        assertThrows(BizException.class, () -> as(a, () -> chat.send(dto)).call());
        dto.setClientMessageId("second");
        var second = (org.examplexxx.trainlog.vo.ChatMessageVO) as(a, () -> chat.send(dto)).call();
        dto.setClientMessageId("third");
        as(a, () -> chat.send(dto)).call();
        assertEquals(1, as(b, () -> chat.markRead(a.getId(), first.getId())).call());
        assertEquals(2, mapper.countUnread(b.getId()));
        var newer = (List<?>) as(b, () -> chat.history(a.getId(), null, first.getId(), 1)).call();
        assertEquals(second.getId(), ((org.examplexxx.trainlog.vo.ChatMessageVO) newer.get(0)).getId());
        assertEquals(0, as(b, () -> chat.markRead(a.getId(), first.getId())).call());
    }

    @Test
    void successfulLoginCounterIsAtomicAcrossConnections() throws Exception {
        var a = user("USER");
        var jobs = new ArrayList<Callable<Object>>();
        for (int i = 0; i < 16; i++) jobs.add(() -> users.updateLoginInfo(a));
        assertEquals(16, success(race(jobs.toArray(Callable[]::new))));
        assertEquals(16, users.findById(a.getId()).getLoginCount());
    }

    @Test
    void staleProfileUpdateRejectedAndNutritionWriteFailureRollsBack() throws Exception {
        var a = user("USER");
        var target = sql.getMapper(UserNutritionTargetMapper.class);
        var auth = transactionProxy(new AuthServiceImpl(users, target, null, null, null, null, null, null, null, null, null, null), AuthService.class);
        ProfileDTO p1 = new ProfileDTO(); p1.setProfileVersion(0); p1.setAge(22); p1.setGender("MALE");
        p1.setHeightCm(java.math.BigDecimal.valueOf(178)); p1.setWeightKg(java.math.BigDecimal.valueOf(70));
        ProfileDTO p2 = new ProfileDTO(); p2.setProfileVersion(0); p2.setAge(23); p2.setGender("MALE");
        p2.setHeightCm(java.math.BigDecimal.valueOf(185)); p2.setWeightKg(java.math.BigDecimal.valueOf(80));
        var results = race(as(a, () -> auth.updateProfile(p1)), as(a, () -> auth.updateProfile(p2)));
        assertEquals(1, success(results));
        assertEquals(1, users.findById(a.getId()).getProfileVersion());
        int expectedWeight = users.findById(a.getId()).getAge() == 22 ? 70 : 80;
        assertEquals(expectedWeight, target.findByUserId(a.getId()).getWeightKg().intValueExact());
        var failing = mock(UserNutritionTargetMapper.class);
        when(failing.upsert(any())).thenThrow(new IllegalStateException("fixture rollback"));
        var broken = transactionProxy(new AuthServiceImpl(users, failing, null, null, null, null, null, null, null, null, null, null), AuthService.class);
        p2.setProfileVersion(1);
        assertThrows(IllegalStateException.class, () -> as(a, () -> broken.updateProfile(p2)).call());
        assertEquals(1, users.findById(a.getId()).getProfileVersion());
        assertEquals(expectedWeight, target.findByUserId(a.getId()).getWeightKg().intValueExact());
    }


    @BeforeAll
    static void initialize() throws Exception {
        String database = System.getenv("TRAINLOG_CONCURRENCY_TEST_DB");
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:3306/" + database
                + "?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=UTF-8",
                System.getenv("TRAINLOG_DATASOURCE_USERNAME"), System.getenv("TRAINLOG_DATASOURCE_PASSWORD"));
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(db);
        var config = new org.apache.ibatis.session.Configuration();
        config.setMapUnderscoreToCamelCase(true);
        factory.setConfiguration(config);
        factory.setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/*.xml"));
        sql = new SqlSessionTemplate(factory.getObject());
        tm = new DataSourceTransactionManager(db);
        users = sql.getMapper(AuthMapper.class);
        var coachMapper = sql.getMapper(CoachMapper.class);
        var programMapper = sql.getMapper(TrainingProgramMapper.class);
        var itemMapper = sql.getMapper(TrainingProgramItemMapper.class);
        friends = transactionProxy(new FriendServiceImpl(sql.getMapper(UserFriendMapper.class), users, sql.getMapper(ChatMessageMapper.class)), FriendService.class);
        programs = transactionProxy(new TrainingProgramServiceImpl(programMapper, itemMapper, coachMapper, users), TrainingProgramService.class);
        coaches = transactionProxy(new CoachServiceImpl(coachMapper, users, sql.getMapper(TrainingRecordMapper.class), programMapper, itemMapper), CoachService.class);
        recognitionTasks = sql.getMapper(DietRecognitionTaskMapper.class);
        var limiter = mock(RedisRateLimiterUtil.class);
        when(limiter.allow(anyString(), anyInt(), any())).thenReturn(true);
        var recognitionService = transactionProxy(new DietRecognitionTaskServiceImpl(recognitionTasks,
                new DietServiceImpl(sql.getMapper(DietRecordMapper.class)), users, limiter), DietRecognitionTaskService.class);
        producer = new DietRecognitionProducer(null, recognitionTasks, recognitionService);
        messages = sql.getMapper(AssistantMessageMapper.class);
    }

    private static <T> T transactionProxy(Object service, Class<T> type) {
        var tx = new TransactionInterceptor();
        tx.setTransactionManager(tm);
        tx.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        var proxy = new ProxyFactory(service);
        proxy.addAdvice(tx);
        return type.cast(proxy.getProxy());
    }

    private SysUser user(String role) {
        SysUser u = new SysUser();
        u.setUsername("concurrent_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        u.setNickname(u.getUsername());
        u.setPasswordHash("fixture");
        u.setEnabled(1);
        u.setCreatedAt(LocalDateTime.now());
        u.setLoginCount(0);
        users.insert(u);
        if ("COACH".equals(role)) users.updateRole(u.getId(), role);
        u.setRole(role);
        return u;
    }

    private record Outcome(Object value, BizException failure) {}

    private Callable<Object> as(SysUser u, Supplier<?> action) {
        return () -> {
            BaseContext.setCurrentId(u.getId());
            BaseContext.setRole(u.getRole());
            try { return action.get(); }
            finally { BaseContext.clear(); }
        };
    }

    @SafeVarargs
    private final List<Outcome> race(Callable<Object>... actions) throws Exception {
        var executor = Executors.newFixedThreadPool(actions.length);
        var ready = new CountDownLatch(actions.length);
        var start = new CountDownLatch(1);
        try {
            var futures = new ArrayList<Future<Outcome>>();
            for (var action : actions) futures.add(executor.submit(() -> {
                ready.countDown();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                try { return new Outcome(action.call(), null); }
                catch (BizException e) { return new Outcome(null, e); }
            }));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            var results = new ArrayList<Outcome>();
            for (var future : futures) results.add(future.get(30, TimeUnit.SECONDS));
            return results;
        } finally { executor.shutdownNow(); }
    }

    private long success(List<Outcome> results) {
        return results.stream().filter(o -> o.failure() == null).count();
    }

    @Test
    void reciprocalRequestsAndAcceptRejectOnlyCreateOneRelation() throws Exception {
        var a = user("USER");
        var b = user("USER");
        var results = race(as(a, () -> { friends.sendRequest(b.getId()); return true; }),
                as(b, () -> { friends.sendRequest(a.getId()); return true; }));
        assertEquals(2, success(results));
        var mapper = sql.getMapper(UserFriendMapper.class);
        assertEquals("ACCEPTED", mapper.findRelation(a.getId(), b.getId()).getStatus());
        assertEquals(1, mapper.findAcceptedFriends(a.getId()).size());
        var c = user("USER");
        as(a, () -> { friends.sendRequest(c.getId()); return true; }).call();
        results = race(as(c, () -> { friends.accept(a.getId()); return true; }),
                as(c, () -> { friends.reject(a.getId()); return true; }));
        assertEquals(1, success(results));
    }

    private TrainingProgramDTO plan(String name, Integer version) {
        var dto = new TrainingProgramDTO();
        dto.setName(name);
        dto.setGoal("MAINTAIN");
        dto.setVersion(version);
        return dto;
    }

    @Test
    @SuppressWarnings("unchecked")
    void concurrentCreationRespectsLimitAndSingleActiveAndStaleEdit() throws Exception {
        var student = user("USER");
        Callable<Object>[] calls = IntStream.range(0, 12).mapToObj(i ->
                as(student, () -> programs.create(plan("训练计划" + i, null)))).toArray(Callable[]::new);
        assertEquals(10, success(race(calls)));
        var all = sql.getMapper(TrainingProgramMapper.class).findByUser(student.getId());
        assertEquals(10, all.size());
        assertEquals(1, all.stream().filter(p -> Boolean.TRUE.equals(p.getActive())).count());
        var first = all.get(0);
        var edits = race(as(student, () -> programs.update(first.getId(), plan("修改一", first.getVersion()))),
                as(student, () -> programs.update(first.getId(), plan("修改二", first.getVersion()))));
        assertEquals(1, success(edits));
        assertEquals(first.getVersion() + 1, sql.getMapper(TrainingProgramMapper.class)
                .findById(first.getId(), student.getId()).getVersion());
    }

    @Test
    void concurrentCoachInvitationsAcceptanceAndEndVsTaskCreation() throws Exception {
        var a = user("COACH");
        var b = user("COACH");
        var student = user("USER");
        var invitations = race(as(a, () -> coaches.invite(student.getUsername())),
                as(a, () -> coaches.invite(student.getUsername())),
                as(b, () -> coaches.invite(student.getUsername())));
        assertEquals(2, success(invitations));
        var invites = invitations.stream().filter(o -> o.failure() == null)
                .map(o -> (CoachInvitation) o.value()).toList();
        var accepted = race(as(student, () -> coaches.accept(invites.get(0).getId())),
                as(student, () -> coaches.accept(invites.get(1).getId())));
        assertEquals(1, success(accepted));
        var relation = (CoachRelation) accepted.stream().filter(o -> o.failure() == null).findFirst().orElseThrow().value();
        var coach = relation.getCoachId().equals(a.getId()) ? a : b;
        var monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        var task = new CoachTaskDTO();
        task.setCategory("CARDIO"); task.setType("INCLINE");
        var ending = race(as(coach, () -> coaches.addTask(student.getId(), monday, task)),
                as(student, () -> { coaches.end(relation.getId()); return true; }));
        assertTrue(success(ending) >= 1);
        var mapper = sql.getMapper(CoachMapper.class);
        assertNull(mapper.activeStudentRelation(student.getId()));
        assertTrue(mapper.weekTasks(student.getId(), monday).stream()
                .noneMatch(row -> Objects.equals(row.getCoachRelationId(), relation.getId())));
    }

    private AssistantServiceImpl assistant(Executor executor) {
        return new AssistantServiceImpl(null, new ArkProperties(), messages, users,
                sql.getMapper(UserNutritionTargetMapper.class), sql.getMapper(TrainingRecordMapper.class),
                sql.getMapper(DietRecordMapper.class), sql.getMapper(WorkoutMapper.class), executor, Runnable::run, tm);
    }

    @Test
    void onePendingAssistantTaskTimeoutAndQueueRejection() throws Exception {
        var student = user("USER");
        var queue = new ConcurrentLinkedQueue<Runnable>();
        var assistant = assistant(queue::add);
        var result = race(as(student, () -> assistant.chatAsync("问题一", null)), as(student, () -> assistant.chatAsync("问题二", null)));
        assertEquals(1, success(result));
        assertEquals(1, queue.size());
        assertEquals(1, messages.countPending(student.getId()));
        var id = ((AssistantChatResultVO) result.stream().filter(o -> o.failure() == null)
                .findFirst().orElseThrow().value()).getMessageId();
        messages.expirePending(0, "测试超时");
        assertEquals(0, messages.updateContent(id, "迟到结果", "DONE"));
        assertEquals("FAILED", messages.findById(id).getStatus());
        var rejecting = assistant(command -> { throw new RejectedExecutionException("测试拒绝"); });
        var rejected = (AssistantChatResultVO) as(student, () -> rejecting.chatAsync("重试", null)).call();
        assertEquals("FAILED", messages.findById(rejected.getMessageId()).getStatus());
        assertEquals(0, messages.countPending(student.getId()));
    }

    @Test
    void assistantConversationIsolationStopAndRetry() throws Exception {
        var owner = user("USER");
        var outsider = user("USER");
        var queue = new ConcurrentLinkedQueue<Runnable>();
        var assistant = assistant(queue::add);
        var first = (AssistantChatResultVO) as(owner, () -> assistant.chatAsync("first question", null)).call();
        Long firstThread = messages.findById(first.getMessageId()).getConversationId();
        assertNotNull(firstThread);
        assertThrows(BizException.class, () -> as(outsider, () -> assistant.history(100, firstThread)).call());
        assertThrows(BizException.class, () -> as(outsider, () -> assistant.stop(first.getMessageId())).call());
        as(owner, () -> assistant.stop(first.getMessageId())).call();
        assertEquals("STOPPED", messages.findById(first.getMessageId()).getStatus());
        assertEquals(0, messages.updateContent(first.getMessageId(), "late", "DONE"));
        var second = (org.examplexxx.trainlog.vo.AssistantConversationVO) as(owner, assistant::createConversation).call();
        var next = (AssistantChatResultVO) as(owner, () -> assistant.chatAsync("other question", second.getId())).call();
        assertEquals(2, ((List<?>) as(owner, () -> assistant.history(100, firstThread)).call()).size());
        assertEquals(2, ((List<?>) as(owner, () -> assistant.history(100, second.getId())).call()).size());
        as(owner, () -> assistant.stop(next.getMessageId())).call();
        var retry = (AssistantChatResultVO) as(owner, () -> assistant.retry(first.getMessageId())).call();
        assertNotEquals(first.getMessageId(), retry.getMessageId());
        assertEquals("SUPERSEDED", messages.findById(first.getMessageId()).getStatus());
        assertEquals(firstThread, messages.findById(retry.getMessageId()).getConversationId());
        assertEquals(3, ((List<?>) as(owner, () -> assistant.history(100, firstThread)).call()).size());
        as(owner, () -> assistant.stop(retry.getMessageId())).call();
        assertEquals(0, messages.countPending(owner.getId()));
    }

    @Test
    void exerciseTrendAggregatesSetsAndLegacyRecordsByDateAndOwner() {
        var owner=user("USER"); var outsider=user("USER");
        var records=sql.getMapper(TrainingRecordMapper.class);
        var workouts=sql.getMapper(WorkoutMapper.class);
        LocalDate today=LocalDate.now();
        java.util.function.BiFunction<Long,LocalDate,TrainingRecord> add=(uid,date)->{
            var r=new TrainingRecord(); r.setUserId(uid); r.setTitle("trend fixture"); r.setCategory("STRENGTH"); r.setType("CHEST");
            r.setTrainingDate(date); r.setDurationMinutes(10); r.setSets(2); r.setReps(5); r.setWeightKg(java.math.BigDecimal.valueOf(40));
            r.setCalories(0); r.setCalorieStatus("READY"); r.setCalorieAttempts(0); r.setCreatedAt(LocalDateTime.now()); r.setUpdatedAt(LocalDateTime.now());
            records.insert(r); return r;
        };
        var detailed=add.apply(owner.getId(),today);
        var first=new TrainingSetDTO(); first.setSetNumber(1); first.setReps(8); first.setWeightKg(java.math.BigDecimal.valueOf(50)); first.setRestSeconds(0);
        var second=new TrainingSetDTO(); second.setSetNumber(2); second.setReps(6); second.setWeightKg(java.math.BigDecimal.valueOf(60)); second.setRestSeconds(0);
        workouts.insertSets(detailed.getId(),List.of(first,second));
        add.apply(owner.getId(),today); add.apply(owner.getId(),today.minusDays(1)); add.apply(outsider.getId(),today);
        var trend=workouts.exerciseTrend(owner.getId(),null,"trend fixture",today.minusDays(1),today);
        assertEquals(2,trend.size());
        var day=trend.get(1);
        assertEquals(2L,day.getRecordCount()); assertEquals(4L,day.getSets()); assertEquals(24L,day.getReps());
        assertEquals(0,day.getMaxWeight().compareTo(java.math.BigDecimal.valueOf(60)));
        assertEquals(0,day.getVolume().compareTo(java.math.BigDecimal.valueOf(1160)));
        assertEquals(1,workouts.exerciseTrend(outsider.getId(),null,"trend fixture",today,today).size());
    }

    private String recognize(String requestId) {
        var dto = new DietRecognitionDTO();
        dto.setRequestId(requestId);
        dto.setImageUrl("https://example.invalid/meal.jpg");
        dto.setMealType("LUNCH");
        return producer.submit(dto);
    }

    @Test
    @SuppressWarnings("unchecked")
    void concurrentRecognitionRetriesShareTaskAndRespectPendingQuota() throws Exception {
        var student = user("USER");
        Callable<Object>[] retries = IntStream.range(0, 8).mapToObj(i ->
                as(student, () -> recognize("same-request"))).toArray(Callable[]::new);
        var results = race(retries);
        assertEquals(8, success(results));
        assertEquals(1, results.stream().map(Outcome::value).distinct().count());
        var more = race(as(student, () -> recognize("second")),
                as(student, () -> recognize("third")), as(student, () -> recognize("fourth")));
        assertEquals(2, success(more));
        assertEquals(3, recognitionTasks.countPendingByUser(student.getId()));
        assertEquals(3L, recognitionTasks.queueSnapshot().getPending());
    }
}
