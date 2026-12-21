package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.examplexxx.trainlog.dto.DietRecordDTO;
import org.examplexxx.trainlog.entity.DietRecognitionTask;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.constant.RecognitionStatusConstant;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import org.examplexxx.trainlog.utils.RedisRateLimiterUtil;
import org.examplexxx.trainlog.result.PageResult;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.examplexxx.trainlog.service.DietService;
import org.examplexxx.trainlog.vo.DietRecognitionTaskVO;
import org.examplexxx.trainlog.vo.DietRecognitionVO;
import org.examplexxx.trainlog.vo.RecognitionFailureVO;
import org.examplexxx.trainlog.vo.RecognitionQueueVO;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.Duration;
import java.time.format.DateTimeParseException;

import static org.examplexxx.trainlog.constant.RecognitionConstant.*;

@Service
public class DietRecognitionTaskServiceImpl implements DietRecognitionTaskService {
    private final DietRecognitionTaskMapper tasks;
    private final DietService dietService;
    private final AuthMapper authMapper;
    private final RedisRateLimiterUtil rateLimiter;

    public DietRecognitionTaskServiceImpl(DietRecognitionTaskMapper tasks, DietService dietService,
                                          AuthMapper authMapper, RedisRateLimiterUtil rateLimiter) {
        this.tasks = tasks;
        this.dietService = dietService;
        this.authMapper = authMapper;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public DietRecognitionTaskVO get(String taskId) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        DietRecognitionTask task = tasks.findByTaskId(taskId);
        if (task == null || !userId.equals(task.getUserId())) {
            throw new BizException(ErrorCode.RECOGNITION_TASK_NOT_FOUND);
        }
        return DietRecognitionTaskVO.from(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(String taskId, String deliveryId, DietRecognitionVO result) {
        DietRecognitionTask task = tasks.lockCurrent(taskId, deliveryId);
        if (task == null) {
            // 当前消费者的租约已过期，迟到的结果不能覆盖新一轮。
            return;
        }
        DietRecordDTO dto = new DietRecordDTO();
        dto.setMealType(task.getMealType());
        dto.setEatenDate(task.getEatenDate());
        dto.setFoodName(result.getFoodName());
        dto.setCalories(result.getCalories());
        dto.setProtein(result.getProtein());
        dto.setCarbs(result.getCarbs());
        dto.setFat(result.getFat());
        Long recordId = dietService.createForUser(task.getUserId(), dto, taskId).getId();
        if (recordId == null || tasks.complete(taskId, deliveryId, recordId) != 1) {
            throw new BizException(ErrorCode.RECOGNITION_STALE);
        }
        tasks.clearParts(taskId);
    }

    @Override
    public boolean fail(String deliveryId, String expectedStatus, ErrorCode reason, boolean expiredOnly) {
        if (!StringUtils.hasText(deliveryId)) {
            return false;
        }
        return tasks.fail(deliveryId, expectedStatus, reason.getMessage(), MAX_ATTEMPTS,
                BACKOFF_SECONDS, expiredOnly) == 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adoptLegacy(DietRecognitionMessageDTO message, boolean fromDlq) {
        String source = StringUtils.hasText(message.getImageUrl()) ? message.getImageUrl() : message.getImageBase64();
        if (!StringUtils.hasText(source) || !StringUtils.hasText(message.getEatenDate())) {
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(message.getEatenDate());
        } catch (DateTimeParseException ex) {
            return;
        }
        if (tasks.adoptLegacy(message.getTaskId(), message.getUserId(), date, fromDlq) == 1) {
            saveSource(message.getTaskId(), source);
        }
    }

    private void saveSource(String taskId, String source) {
        for (int start = 0; start < source.length(); start += SOURCE_PART_SIZE) {
            int end = Math.min(start + SOURCE_PART_SIZE, source.length());
            tasks.savePart(taskId, start / SOURCE_PART_SIZE, source.substring(start, end));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String enqueue(DietRecognitionTask task, String source) {
        // 查询、配额检查与写入在用户行锁下执行；同一请求重试不产生新任务。
        UserWriteLockUtil.lock(authMapper, task.getUserId());
        String existing = task.getRequestId() == null ? null : tasks.findTaskIdByRequest(task.getUserId(), task.getRequestId());
        if (existing != null) return existing;
        if (!rateLimiter.allow(RedisKeyConstant.RECOGNITION_RATE_LIMIT + task.getUserId(), MAX_SUBMISSIONS_PER_MINUTE, Duration.ofMinutes(1)))
            throw new BizException(ErrorCode.AI_RATE_LIMITED);
        if (tasks.countPendingByUser(task.getUserId()) >= MAX_PENDING_PER_USER)
            throw new BizException(ErrorCode.RECOGNITION_PENDING_LIMIT);
        tasks.insert(task);
        saveSource(task.getTaskId(), source);
        return task.getTaskId();
    }

    @Override
    public RecognitionQueueVO queueOverview() {
        requireAdmin();
        return tasks.queueSnapshot();
    }

    @Override
    public PageResult<RecognitionFailureVO> failures(int page) {
        requireAdmin();
        long offset = (long) (Math.max(1, page) - 1) * PAGE_SIZE;
        return PageResult.of(tasks.failures(offset, PAGE_SIZE), tasks.failureCount(), PAGE_SIZE);
    }

    @Override
    public PageResult<RecognitionFailureVO> successes(int page) {
        requireAdmin();
        long offset = (long) (Math.max(1, page) - 1) * PAGE_SIZE;
        return PageResult.of(tasks.successes(offset, PAGE_SIZE), tasks.successCount(), PAGE_SIZE);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void replay(String taskId, int manualRetries) {
        requireAdmin();
        DietRecognitionTask task = tasks.findByTaskId(taskId);
        if (task == null || !RecognitionStatusConstant.FAILED.equals(task.getStatus()))
            throw new BizException(ErrorCode.RECOGNITION_REPLAY_CONFLICT);
        UserWriteLockUtil.lock(authMapper, task.getUserId());
        if (tasks.countPendingByUser(task.getUserId()) >= MAX_PENDING_PER_USER)
            throw new BizException(ErrorCode.RECOGNITION_PENDING_LIMIT);
        if (tasks.replay(taskId, manualRetries) != 1) {
            throw new BizException(ErrorCode.RECOGNITION_REPLAY_CONFLICT);
        }
    }

    private void requireAdmin() {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
