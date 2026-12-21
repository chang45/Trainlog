package org.examplexxx.trainlog.mq;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.springframework.stereotype.Component;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.examplexxx.trainlog.constant.RecognitionConstant.*;

/** 只给本进程仍在执行 AI 请求的任务续约；进程退出后由超时扫描接管。 */
@Component
@Slf4j
public class DietRecognitionLeaseManager {
    private final DietRecognitionTaskMapper tasks;
    private final ScheduledExecutorService scheduler;

    public DietRecognitionLeaseManager(DietRecognitionTaskMapper tasks, ScheduledExecutorService scheduler) {
        this.tasks = tasks;
        this.scheduler = scheduler;
    }

    public ScheduledFuture<?> start(String taskId, String deliveryId) {
        AtomicBoolean expired = new AtomicBoolean();
        AtomicBoolean warningLogged = new AtomicBoolean();
        return scheduler.scheduleWithFixedDelay(() -> {
            if (expired.get()) {
                return;
            }
            try {
                if (tasks.renewProcessing(taskId, deliveryId, PROCESSING_TIMEOUT_SECONDS) == 0) {
                    // 已完成或被其他投递接管，不能重新激活旧租约。
                    expired.set(true);
                } else {
                    warningLogged.set(false);
                }
            } catch (RuntimeException ex) {
                // 数据库短暂不可用时继续尝试，恢复后仍需遵守 SQL 的未过期条件。
                if (warningLogged.compareAndSet(false, true)) {
                    log.warn("识别任务续约失败，taskId={}, type={}", taskId, ex.getClass().getSimpleName());
                }
            }
        }, PROCESSING_HEARTBEAT_SECONDS, PROCESSING_HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    public void shutdown() {
        scheduler.shutdownNow();
    }
}
