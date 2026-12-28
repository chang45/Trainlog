package org.examplexxx.trainlog.service.impl;

import com.volcengine.ark.runtime.model.responses.constant.ResponsesConstants;
import com.volcengine.ark.runtime.model.responses.common.ResponsesThinking;
import com.volcengine.ark.runtime.model.responses.content.InputContentItemText;
import com.volcengine.ark.runtime.model.responses.content.OutputContentItem;
import com.volcengine.ark.runtime.model.responses.content.OutputContentItemText;
import com.volcengine.ark.runtime.model.responses.item.BaseItem;
import com.volcengine.ark.runtime.model.responses.item.ItemEasyMessage;
import com.volcengine.ark.runtime.model.responses.item.ItemOutputMessage;
import com.volcengine.ark.runtime.model.responses.item.MessageContent;
import com.volcengine.ark.runtime.model.responses.request.CreateResponsesRequest;
import com.volcengine.ark.runtime.model.responses.request.ResponsesInput;
import com.volcengine.ark.runtime.model.responses.response.ResponseObject;
import com.volcengine.ark.runtime.model.responses.event.outputtext.OutputTextDeltaEvent;
import com.volcengine.ark.runtime.model.responses.event.response.ResponseCompletedEvent;
import com.volcengine.ark.runtime.model.responses.event.response.ResponseFailedEvent;
import com.volcengine.ark.runtime.model.responses.event.response.ResponseInCompleteEvent;
import com.volcengine.ark.runtime.model.responses.event.ErrorEvent;
import com.volcengine.ark.runtime.service.ArkService;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.constant.AssistantConstant;
import org.examplexxx.trainlog.entity.AssistantMessage;
import org.examplexxx.trainlog.entity.DietRecord;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.UserNutritionTarget;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AssistantMessageMapper;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.DietRecordMapper;
import org.examplexxx.trainlog.mapper.TrainingRecordMapper;
import org.examplexxx.trainlog.mapper.UserNutritionTargetMapper;
import org.examplexxx.trainlog.mapper.WorkoutMapper;
import org.examplexxx.trainlog.properties.ArkProperties;
import org.examplexxx.trainlog.service.AssistantService;
import org.examplexxx.trainlog.vo.AssistantChatResultVO;
import org.examplexxx.trainlog.vo.AssistantMessageVO;
import org.examplexxx.trainlog.vo.AssistantConversationVO;
import org.examplexxx.trainlog.vo.AssistantOverviewVO;
import org.examplexxx.trainlog.vo.TrainingStatsVO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.io.IOException;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;

/**
 * 健身 AI 小助手：结合用户训练 / 饮食数据，调用火山方舟大模型回答问题。
 *
 * <p>大模型不可用时，退化为「数据摘要 + 提示」，保证接口始终有回复。
 */
@Service
@Slf4j
public class AssistantServiceImpl implements AssistantService {

    private static final int MAX_MESSAGE_LENGTH = 2000;
    private static final int HISTORY_LIMIT = 6;
    private static final int MAX_OUTPUT_TOKENS = 1500;
    private static final int DEFAULT_HISTORY_SIZE = 20;
    private static final int MAX_HISTORY_SIZE = 100;
    private static final int SUMMARY_DAYS = 7;

    private static final String ROLE_USER = "USER";
    private static final String ROLE_ASSISTANT = "ASSISTANT";

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_DONE = "DONE";
    private static final String STATUS_FAILED = "FAILED";

    private final ArkService arkService;
    private final ArkProperties arkProperties;
    private final AssistantMessageMapper assistantMessageMapper;
    private final AuthMapper authMapper;
    private final UserNutritionTargetMapper nutritionTargetMapper;
    private final TrainingRecordMapper trainingRecordMapper;
    private final DietRecordMapper dietRecordMapper;
    private final WorkoutMapper workoutMapper;
    private final Executor assistantExecutor;
    private final Executor assistantStreamExecutor;
    private final TransactionTemplate transactionTemplate;
    private final ConcurrentHashMap<Long, FutureTask<Void>> running = new ConcurrentHashMap<>();

    private record Submission(AssistantChatResultVO result, List<AssistantMessage> history, String question) {}

    public AssistantServiceImpl(ArkService arkService,
                                ArkProperties arkProperties,
                                AssistantMessageMapper assistantMessageMapper,
                                AuthMapper authMapper,
                                UserNutritionTargetMapper nutritionTargetMapper,
                                TrainingRecordMapper trainingRecordMapper,
                                DietRecordMapper dietRecordMapper,
                                WorkoutMapper workoutMapper,
                                @Qualifier("assistantExecutor") Executor assistantExecutor,
                                @Qualifier("assistantStreamExecutor") Executor assistantStreamExecutor,
                                PlatformTransactionManager transactionManager) {
        this.arkService = arkService;
        this.arkProperties = arkProperties;
        this.assistantMessageMapper = assistantMessageMapper;
        this.authMapper = authMapper;
        this.nutritionTargetMapper = nutritionTargetMapper;
        this.trainingRecordMapper = trainingRecordMapper;
        this.dietRecordMapper = dietRecordMapper;
        this.workoutMapper = workoutMapper;
        this.assistantExecutor = assistantExecutor;
        this.assistantStreamExecutor = assistantStreamExecutor;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public AssistantChatResultVO chatAsync(String message, Long conversationId) {
        Long userId = currentUserId();
        String content = message == null ? "" : message.trim();
        if (content.isEmpty()) {
            throw new BizException(ErrorCode.CHAT_CONTENT_REQUIRED);
        }
        if (content.length() > MAX_MESSAGE_LENGTH) {
            throw new BizException(ErrorCode.CHAT_CONTENT_TOO_LONG);
        }

        // 消息对和占位状态同事务提交，同一用户只允许一个进行中的问题。
        Submission submission = transactionTemplate.execute(status -> {
            UserWriteLockUtil.lock(authMapper, userId);
            if (assistantMessageMapper.countPending(userId) > 0) throw new BizException(ErrorCode.AI_GENERATING);
            Long thread = resolveConversation(userId, conversationId, true);
            List<AssistantMessage> history = assistantMessageMapper.conversationContext(userId, thread, null, HISTORY_LIMIT);
            Collections.reverse(history);
            AssistantMessage userMessage = save(userId, thread, ROLE_USER, content, STATUS_DONE);
            AssistantMessage pending = save(userId, thread, ROLE_ASSISTANT, "", STATUS_PENDING);
            assistantMessageMapper.touchConversation(userId, thread, content.substring(0, Math.min(60, content.length())));
            AssistantChatResultVO result = new AssistantChatResultVO();
            result.setMessageId(pending.getId());
            result.setUserMessage(toVO(userMessage));
            return new Submission(result, history, content);
        });
        return schedule(userId, submission);
    }

    private AssistantChatResultVO schedule(Long userId, Submission submission) {
        // 提交事务后再调度，避免后台线程看不到占位行。
        Long messageId = submission.result().getMessageId();
        FutureTask<Void> task = new FutureTask<>(() -> { generate(userId, submission.question(), submission.history(), messageId); return null; }) {
            @Override protected void done() { running.remove(messageId, this); }
        };
        running.put(messageId, task);
        try {
            assistantExecutor.execute(task);
        } catch (RejectedExecutionException e) {
            running.remove(messageId, task);
            assistantMessageMapper.updateContent(messageId, ErrorCode.AI_BUSY.getMessage(), STATUS_FAILED);
        }
        return submission.result();
    }

    private Long resolveConversation(Long userId, Long id, boolean create) {
        if (id != null) {
            if (assistantMessageMapper.conversation(userId, id) == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
            return id;
        }
        List<AssistantConversationVO> list = assistantMessageMapper.conversations(userId);
        if (!list.isEmpty()) return list.get(0).getId();
        return create ? createConversationFor(userId).getId() : null;
    }

    private AssistantConversationVO createConversationFor(Long userId) {
        AssistantConversationVO conversation = new AssistantConversationVO();
        conversation.setTitle("新对话");
        assistantMessageMapper.insertConversation(userId, conversation);
        return assistantMessageMapper.conversation(userId, conversation.getId());
    }

    @Override public List<AssistantConversationVO> conversations() { return assistantMessageMapper.conversations(currentUserId()); }

    @Override @Transactional public AssistantConversationVO createConversation() {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        if (assistantMessageMapper.conversations(userId).size() >= 200) throw new BizException(ErrorCode.FIELD_INVALID, "会话数量（最多200个）");
        return createConversationFor(userId);
    }

    @Override @Transactional public void deleteConversation(Long id) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        AssistantConversationVO thread = assistantMessageMapper.conversation(userId, id);
        if (thread == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        if (thread.getPendingMessageId() != null) throw new BizException(ErrorCode.AI_GENERATING);
        assistantMessageMapper.deleteConversationMessages(userId, id);
        assistantMessageMapper.deleteConversation(userId, id);
    }

    @Override public AssistantMessageVO stop(Long id) {
        Long userId = currentUserId();
        AssistantMessageVO initial = getMessage(id);
        if (!ROLE_ASSISTANT.equals(initial.getRole())) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        if (assistantMessageMapper.stop(userId, id) > 0) {
            FutureTask<Void> task = running.get(id);
            if (task != null) task.cancel(true);
        }
        return getMessage(id);
    }

    @Override public AssistantChatResultVO retry(Long id) {
        Long userId = currentUserId();
        Submission submission = transactionTemplate.execute(tx -> {
            UserWriteLockUtil.lock(authMapper, userId);
            if (assistantMessageMapper.countPending(userId) > 0) throw new BizException(ErrorCode.AI_GENERATING);
            AssistantMessage old = assistantMessageMapper.findById(id);
            if (old == null || !userId.equals(old.getUserId()) || !ROLE_ASSISTANT.equals(old.getRole()) || old.getConversationId() == null)
                throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
            Long thread = old.getConversationId();
            List<AssistantMessage> latest = assistantMessageMapper.conversationHistory(userId, thread, 1);
            if (latest.isEmpty() || !id.equals(latest.get(0).getId())) throw new BizException(ErrorCode.FIELD_INVALID, "只能重新生成最新回复");
            AssistantMessage question = assistantMessageMapper.previousQuestion(userId, thread, id);
            if (question == null || assistantMessageMapper.supersede(userId, id) != 1) throw new BizException(ErrorCode.FIELD_INVALID, "无法重新生成");
            List<AssistantMessage> history = assistantMessageMapper.conversationContext(userId, thread, question.getId(), HISTORY_LIMIT);
            Collections.reverse(history);
            AssistantMessage pending = save(userId, thread, ROLE_ASSISTANT, "", STATUS_PENDING);
            assistantMessageMapper.touchConversation(userId, thread, null);
            AssistantChatResultVO result = new AssistantChatResultVO();
            result.setMessageId(pending.getId());
            return new Submission(result, history, question.getContent());
        });
        return schedule(userId, submission);
    }

    @Override
    public AssistantMessageVO getMessage(Long id) {
        Long userId = currentUserId();
        AssistantMessage message = id == null ? null : assistantMessageMapper.findById(id);
        if (message == null || !userId.equals(message.getUserId())) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return toVO(message);
    }

    @Override
    public SseEmitter streamMessage(Long id) {
        Long userId = currentUserId();
        AssistantMessageVO initial = getMessage(id);
        if (!ROLE_ASSISTANT.equals(initial.getRole())) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        SseEmitter emitter = new SseEmitter(AssistantConstant.STREAM_TIMEOUT_MS);
        AtomicBoolean open = new AtomicBoolean(true);
        emitter.onCompletion(() -> open.set(false));
        emitter.onError(error -> open.set(false));
        emitter.onTimeout(() -> { open.set(false); emitter.complete(); });
        try {
            assistantStreamExecutor.execute(() -> pushSnapshots(userId, id, initial, emitter, open));
        } catch (RejectedExecutionException e) {
            throw new BizException(ErrorCode.AI_BUSY);
        }
        return emitter;
    }

    /** 从持久化快照推送内容；连接断开不取消后台生成，刷新后可重新订阅。 */
    private void pushSnapshots(Long userId, Long id, AssistantMessageVO initial, SseEmitter emitter, AtomicBoolean open) {
        AssistantMessageVO snapshot = initial;
        String lastContent = null;
        String lastStatus = null;
        long lastSend = 0;
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(AssistantConstant.STREAM_TIMEOUT_MS);
        try {
            while (open.get() && System.nanoTime() < deadline) {
                boolean changed = !Objects.equals(lastContent, snapshot.getContent()) || !Objects.equals(lastStatus, snapshot.getStatus());
                if (changed) {
                    emitter.send(SseEmitter.event().name(AssistantConstant.STREAM_MESSAGE_EVENT)
                            .data(snapshot, MediaType.APPLICATION_JSON));
                    lastContent = snapshot.getContent();
                    lastStatus = snapshot.getStatus();
                    lastSend = System.currentTimeMillis();
                } else if (System.currentTimeMillis() - lastSend >= AssistantConstant.STREAM_HEARTBEAT_MS) {
                    emitter.send(SseEmitter.event().comment("heartbeat"));
                    lastSend = System.currentTimeMillis();
                }
                if (!STATUS_PENDING.equals(snapshot.getStatus())) break;
                Thread.sleep(AssistantConstant.STREAM_POLL_MS);
                AssistantMessage message = assistantMessageMapper.findById(id);
                if (message == null || !userId.equals(message.getUserId())) break;
                snapshot = toVO(message);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | IllegalStateException e) {
            log.debug("AI 助手流式连接已关闭");
        } catch (Exception e) {
            log.warn("AI 助手流式读取失败：{}", e.getClass().getSimpleName());
        } finally {
            emitter.complete();
        }
    }

    /**
     * 后台线程：调用大模型并写回结果。
     */
    private void generate(Long userId, String question, List<AssistantMessage> history, Long messageId) {
        StringBuilder partial = new StringBuilder();
        long[] lastWrite = {0};
        try {
            AssistantMessage pending = assistantMessageMapper.findById(messageId);
            if (pending == null || !STATUS_PENDING.equals(pending.getStatus())) return;
            String reply;
            String resultStatus = STATUS_DONE;
            if (!StringUtils.hasText(arkProperties.getApiKey()) || !StringUtils.hasText(arkProperties.getModel())) {
                log.debug("ark.api-key 未配置，AI 助手返回数据摘要");
                reply = fallbackReply(userId);
                resultStatus = STATUS_FAILED;
            } else {
                try {
                    reply = callArk(userId, question, history, delta -> {
                        partial.append(delta);
                        long now = System.currentTimeMillis();
                        if (now - lastWrite[0] >= AssistantConstant.STREAM_WRITE_INTERVAL_MS) {
                            if (assistantMessageMapper.updateContent(messageId, partial.toString(), STATUS_PENDING) == 0)
                                throw new BizException(ErrorCode.AI_GENERATION_TIMEOUT);
                            lastWrite[0] = now;
                        }
                    });
                } catch (Exception e) {
                    if (Thread.currentThread().isInterrupted()) return;
                    log.warn("AI 助手调用失败：{}", e.getClass().getSimpleName());
                    if (partial.length() > 0) {
                        assistantMessageMapper.updateContent(messageId, partial + "\n\n" + ErrorCode.AI_GENERATION_FAILED.getMessage(), STATUS_FAILED);
                        return;
                    }
                    reply = fallbackReply(userId);
                    resultStatus = STATUS_FAILED;
                }
            }
            if (assistantMessageMapper.updateContent(messageId, reply, resultStatus) > 0 && STATUS_DONE.equals(resultStatus) && pending.getConversationId() != null) {
                try {
                    workoutMapper.addNotification(userId, "assistant:" + messageId, "ASSISTANT", "AI 回复已完成", "小练已完成回复，点击查看。", "/assistant?conversation=" + pending.getConversationId());
                } catch (Exception e) { log.warn("AI 回复通知写入失败：{}", e.getClass().getSimpleName()); }
            }
        } catch (Exception e) {
            log.error("AI 助手异步生成失败", e);
            assistantMessageMapper.updateContent(messageId, (partial.length() == 0 ? "" : partial + "\n\n") + ErrorCode.AI_GENERATION_FAILED.getMessage(), STATUS_FAILED);
        }
    }

    @Override
    public List<AssistantMessageVO> history(int limit, Long conversationId) {
        Long userId = currentUserId();
        int size = limit <= 0 ? DEFAULT_HISTORY_SIZE : Math.min(limit, MAX_HISTORY_SIZE);
        Long thread = resolveConversation(userId, conversationId, false);
        if (thread == null) return List.of();
        List<AssistantMessage> list = assistantMessageMapper.conversationHistory(userId, thread, size);
        Collections.reverse(list);
        List<AssistantMessageVO> result = new ArrayList<>();
        for (AssistantMessage message : list) {
            result.add(toVO(message));
        }
        return result;
    }

    @Override
    @Transactional
    public void clear(Long conversationId) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        Long thread = resolveConversation(userId, conversationId, false);
        if (thread == null) return;
        if (assistantMessageMapper.conversation(userId, thread).getPendingMessageId() != null) throw new BizException(ErrorCode.AI_GENERATING);
        assistantMessageMapper.deleteConversationMessages(userId, thread);
    }

    @Override
    public AssistantOverviewVO overview() {
        Long userId = currentUserId();
        AssistantOverviewVO vo = new AssistantOverviewVO();

        SysUser user = authMapper.findById(userId);
        UserNutritionTarget target = nutritionTargetMapper.findByUserId(userId);
        if (user != null) {
            vo.setNickname(StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername());
            vo.setAge(user.getAge());
            vo.setGender(user.getGender());
        }
        if (target != null) {
            vo.setHeightCm(target.getHeightCm());
            vo.setWeightKg(target.getWeightKg());
            vo.setDailyCalories(target.getDailyCalories());
            vo.setProteinNormal(target.getProteinNormal());
        }

        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(SUMMARY_DAYS - 1L);
        TrainingStatsVO stats = trainingRecordMapper.totals(userId, from, to);
        if (stats != null) {
            vo.setTrainingSessions(stats.getSessions());
            vo.setTrainingMinutes(stats.getTotalMinutes());
            vo.setTrainingCalories(stats.getTotalCalories());
            vo.setTrainingDistanceKm(stats.getTotalDistanceKm());
        }

        int calorieSum = 0;
        BigDecimal proteinSum = BigDecimal.ZERO;
        int dietDays = 0;
        for (int i = 0; i < SUMMARY_DAYS; i++) {
            List<DietRecord> records = dietRecordMapper.findByUserAndDate(userId, from.plusDays(i));
            if (records == null || records.isEmpty()) {
                continue;
            }
            dietDays++;
            for (DietRecord record : records) {
                if (record.getCalories() != null) {
                    calorieSum += record.getCalories();
                }
                if (record.getProtein() != null) {
                    proteinSum = proteinSum.add(record.getProtein());
                }
            }
        }
        vo.setDietDays(dietDays);
        if (dietDays > 0) {
            vo.setDietAvgCalories(calorieSum / dietDays);
            vo.setDietAvgProtein(proteinSum.divide(BigDecimal.valueOf(dietDays), 0, RoundingMode.HALF_UP).intValue());
        }
        return vo;
    }

    // ==================== 调用大模型 ====================

    private String callArk(Long userId, String question, List<AssistantMessage> history, Consumer<String> onDelta) {
        ResponsesInput.Builder input = ResponsesInput.builder();
        for (AssistantMessage message : history) {
            input.addListItem(ItemEasyMessage.builder()
                    .role(ROLE_USER.equals(message.getRole())
                            ? ResponsesConstants.MESSAGE_ROLE_USER
                            : "assistant")
                    .content(MessageContent.builder()
                            .addListItem(InputContentItemText.builder()
                                    .text(message.getContent())
                                    .build())
                            .build())
                    .build());
        }
        input.addListItem(ItemEasyMessage.builder()
                .role(ResponsesConstants.MESSAGE_ROLE_USER)
                .content(MessageContent.builder()
                        .addListItem(InputContentItemText.builder()
                                .text(question)
                                .build())
                        .build())
                .build());

        CreateResponsesRequest request = CreateResponsesRequest.builder()
                .model(arkProperties.getModel())
                .instructions(buildInstructions(userId))
                .temperature(0.7)
                // 普通健身对话不需要长时间深度思考，避免推理消耗全部输出预算。
                .thinking(ResponsesThinking.builder().type(ResponsesConstants.THINKING_TYPE_DISABLED).build())
                .maxOutputTokens((long) MAX_OUTPUT_TOKENS)
                .stream(true)
                .input(input.build())
                .build();

        StringBuilder text = new StringBuilder();
        AtomicReference<ResponseObject> completed = new AtomicReference<>();
        AtomicBoolean finished = new AtomicBoolean(false);
        arkService.streamResponse(request).blockingForEach(event -> {
            if (event instanceof OutputTextDeltaEvent delta && delta.getDelta() != null && !delta.getDelta().isEmpty()) {
                text.append(delta.getDelta());
                onDelta.accept(delta.getDelta());
            } else if (event instanceof ResponseCompletedEvent done) {
                completed.set(done.getResponse());
                finished.set(true);
            } else if (event instanceof ResponseInCompleteEvent incomplete) {
                ResponseObject response = incomplete.getResponse();
                log.warn("AI 助手流式回复未完成，原因：{}", response == null || response.getIncompleteDetails() == null
                        ? "unknown" : response.getIncompleteDetails().getReason());
                throw new BizException(ErrorCode.AI_GENERATION_FAILED);
            } else if (event instanceof ResponseFailedEvent failed) {
                ResponseObject response = failed.getResponse();
                log.warn("AI 助手模型生成失败，错误码：{}", response == null || response.getError() == null
                        ? "unknown" : response.getError().getCode());
                throw new BizException(ErrorCode.AI_GENERATION_FAILED);
            } else if (event instanceof ErrorEvent error) {
                log.warn("AI 助手流式接口错误，错误码：{}", error.getCode());
                throw new BizException(ErrorCode.AI_GENERATION_FAILED);
            }
        });
        if (!finished.get()) {
            log.warn("AI 助手流式连接结束但未收到 completed 事件");
            throw new BizException(ErrorCode.AI_GENERATION_FAILED);
        }
        String finalText = extractText(completed.get());
        if (!StringUtils.hasText(finalText)) finalText = text.toString();
        return StringUtils.hasText(finalText) ? finalText : "我没太理解，你可以换个问法吗？";
    }

    /**
     * 系统提示词：角色设定 + 用户数据摘要。
     */
    private String buildInstructions(Long userId) {
        return "你是 TrainLog 应用的健身 AI 助手，名叫「小练」，帮助用户解答健身、营养、恢复、训练计划相关的问题。\n"
                + "回答要求：\n"
                + "1. 用中文，口语化、简洁，分点作答；\n"
                + "2. 涉及用户数据时说明来源（如「最近 7 天」），不要编造；\n"
                + "3. 不确定的医学问题建议咨询专业人士；\n"
                + "4. 单次回答控制在 300 字以内。\n\n"
                + "【用户数据】\n"
                + buildDataSummary(userId);
    }

    /**
     * 用户数据摘要：资料 + 最近 7 天训练 + 最近 7 天饮食。
     */
    private String buildDataSummary(Long userId) {
        StringBuilder sb = new StringBuilder();
        SysUser user = authMapper.findById(userId);
        UserNutritionTarget target = nutritionTargetMapper.findByUserId(userId);

        if (user != null) {
            sb.append("昵称：")
                    .append(StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername())
                    .append('\n');
            if (user.getAge() != null) {
                sb.append("年龄：").append(user.getAge()).append(" 岁\n");
            }
            if (user.getGender() != null) {
                sb.append("性别：").append("MALE".equals(user.getGender()) ? "男" : "女").append('\n');
            }
        }
        if (target != null) {
            if (target.getHeightCm() != null) {
                sb.append("身高：").append(target.getHeightCm()).append(" cm\n");
            }
            if (target.getWeightKg() != null) {
                sb.append("体重：").append(target.getWeightKg()).append(" kg\n");
            }
            if (target.getDailyCalories() != null) {
                sb.append("每日热量目标：").append(target.getDailyCalories()).append(" kcal\n");
            }
            if (target.getProteinNormal() != null) {
                sb.append("每日蛋白目标：").append(target.getProteinNormal()).append(" g\n");
            }
        }

        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(SUMMARY_DAYS - 1L);
        TrainingStatsVO stats = trainingRecordMapper.totals(userId, from, to);
        if (stats != null) {
            sb.append("\n最近 ").append(SUMMARY_DAYS).append(" 天训练：")
                    .append(stats.getSessions()).append(" 次，")
                    .append(stats.getTotalMinutes()).append(" 分钟，消耗 ")
                    .append(stats.getTotalCalories()).append(" kcal");
            if (stats.getTotalDistanceKm() != null
                    && stats.getTotalDistanceKm().compareTo(BigDecimal.ZERO) > 0) {
                sb.append("，距离 ").append(stats.getTotalDistanceKm()).append(" km");
            }
            sb.append('\n');
        }

        List<TrainingStatsVO.TypeStat> byType = trainingRecordMapper.byType(userId, from, to);
        if (byType != null && !byType.isEmpty()) {
            sb.append("训练类型分布：");
            for (TrainingStatsVO.TypeStat stat : byType) {
                sb.append(stat.getType()).append(' ').append(stat.getSessions())
                        .append(" 次 ").append(stat.getMinutes()).append(" 分钟；");
            }
            sb.append('\n');
        }

        int calorieSum = 0;
        BigDecimal proteinSum = BigDecimal.ZERO;
        int dietDays = 0;
        for (int i = 0; i < SUMMARY_DAYS; i++) {
            List<DietRecord> records = dietRecordMapper.findByUserAndDate(userId, from.plusDays(i));
            if (records == null || records.isEmpty()) {
                continue;
            }
            dietDays++;
            for (DietRecord record : records) {
                if (record.getCalories() != null) {
                    calorieSum += record.getCalories();
                }
                if (record.getProtein() != null) {
                    proteinSum = proteinSum.add(record.getProtein());
                }
            }
        }
        if (dietDays > 0) {
            sb.append("\n最近 ").append(SUMMARY_DAYS).append(" 天饮食（有记录 ")
                    .append(dietDays).append(" 天）：日均 ")
                    .append(calorieSum / dietDays).append(" kcal，日均蛋白 ")
                    .append(proteinSum.divide(BigDecimal.valueOf(dietDays), 0, RoundingMode.HALF_UP))
                    .append(" g\n");
        } else {
            sb.append("\n最近 ").append(SUMMARY_DAYS).append(" 天没有饮食记录\n");
        }

        return sb.toString();
    }

    /**
     * 大模型不可用时的兜底：返回数据摘要 + 提示。
     */
    private String fallbackReply(Long userId) {
        return "AI 助手暂时不可用（未配置大模型或调用失败）。\n\n"
                + "这里是你最近的数据摘要：\n"
                + buildDataSummary(userId)
                + "\n你可以稍后再试，或者先根据上面的数据调整训练和饮食。";
    }

    private String extractText(ResponseObject response) {
        if (response == null || response.getOutput() == null) {
            return null;
        }
        // 注意：Ark 的回复可能被拆成多个 content item，需要全部拼接，不能只取第一个
        StringBuilder sb = new StringBuilder();
        for (BaseItem item : response.getOutput()) {
            if (item instanceof ItemOutputMessage message && message.getContent() != null) {
                for (OutputContentItem content : message.getContent()) {
                    if (content instanceof OutputContentItemText text && text.getText() != null) {
                        sb.append(text.getText());
                    }
                }
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    // ==================== 工具 ====================

    private AssistantMessage save(Long userId, Long conversationId, String role, String content, String status) {
        AssistantMessage message = new AssistantMessage();
        message.setUserId(userId);
        message.setConversationId(conversationId);
        message.setRole(role);
        message.setContent(content);
        message.setStatus(status);
        assistantMessageMapper.insert(message);
        // 使用数据库时间，与超时回收条件一致，避免应用实例间时钟偏差。
        return assistantMessageMapper.findById(message.getId());
    }

    private AssistantMessageVO toVO(AssistantMessage message) {
        AssistantMessageVO vo = new AssistantMessageVO();
        vo.setId(message.getId());
        vo.setConversationId(message.getConversationId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setStatus(message.getStatus());
        vo.setCreatedAt(message.getCreatedAt());
        return vo;
    }

    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        return userId;
    }
}
