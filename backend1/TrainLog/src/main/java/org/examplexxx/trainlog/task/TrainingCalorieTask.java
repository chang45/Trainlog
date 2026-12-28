package org.examplexxx.trainlog.task;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.dto.CaloriesDTO;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.mapper.TrainingCalorieMapper;
import org.examplexxx.trainlog.service.CaloriesService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.examplexxx.trainlog.constant.TrainingCalorieConstant.*;

@Component
@Slf4j
public class TrainingCalorieTask {
    private final TrainingCalorieMapper mapper;
    private final CaloriesService calories;
    private final Executor executor;

    public TrainingCalorieTask(TrainingCalorieMapper mapper, CaloriesService calories,
                               @Qualifier("trainingCalorieExecutor") Executor executor) {
        this.mapper = mapper;
        this.calories = calories;
        this.executor = executor;
    }

    @Scheduled(fixedDelay = SCAN_INTERVAL_MS)
    public void scan() {
        mapper.failExpired(MAX_ATTEMPTS);
        for (TrainingRecord candidate : mapper.due(BATCH_SIZE, MAX_ATTEMPTS)) {
            try {
                executor.execute(() -> process(candidate));
            } catch (RejectedExecutionException ex) {
                // 线程池满时保持数据库原状态，下次扫描继续，不丢任务、不阻塞请求。
                break;
            }
        }
    }

    void process(TrainingRecord candidate) {
        Long id = candidate.getId();
        String job = candidate.getCalorieJobId();
        int previous = candidate.getCalorieAttempts();
        int attempt = previous + 1;
        boolean acquired = false;
        try {
            if (mapper.claim(id, job, previous, MAX_ATTEMPTS, LEASE_SECONDS) == 0) return;
            acquired = true;
            TrainingRecord record = mapper.claimed(id, job, attempt);
            if (record == null) return;
            // 不在数据库事务内执行外部 API，避免长时间占用连接和记录锁。
            CaloriesDTO input = new CaloriesDTO();
            input.setType(record.getType());
            input.setDurationMinutes(record.getDurationMinutes());
            input.setDistanceKm(record.getDistanceKm());
            input.setSets(record.getSets());
            input.setReps(record.getReps());
            input.setWeightKg(record.getWeightKg());
            input.setIntensity(record.getIntensity());
            var result = calories.estimateForUser(record.getUserId(), input);
            if (result == null || result.getCalories() <= 0) throw new IllegalStateException("Invalid calorie result");
            // 按任务编号和尝试次数条件更新，编辑、删除、手填或超时后均不能写回旧结果。
            mapper.complete(id, job, attempt, result.getCalories(), result.getSource());
        } catch (RuntimeException ex) {
            log.warn("训练热量估算失败 recordId={}, attempt={}, error={}", id, attempt, ex.getClass().getSimpleName());
            if (!acquired) return;
            try {
                mapper.fail(id, job, attempt, MAX_ATTEMPTS, RETRY_SECONDS * attempt);
            } catch (RuntimeException retryFailure) {
                // 数据库临时不可用时由租约超时恢复，避免任务永久卡住。
                log.warn("热量任务重试状态写入失败 recordId={}", id);
            }
        }
    }
}
