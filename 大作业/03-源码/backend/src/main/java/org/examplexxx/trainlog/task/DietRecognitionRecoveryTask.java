package org.examplexxx.trainlog.task;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.constant.RecognitionStatusConstant;
import org.examplexxx.trainlog.entity.DietRecognitionTask;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.examplexxx.trainlog.mq.DietRecognitionProducer;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import static org.examplexxx.trainlog.constant.RecognitionConstant.*;

@Component
@Slf4j
public class DietRecognitionRecoveryTask {
    private final DietRecognitionTaskMapper tasks;
    private final DietRecognitionTaskService service;
    private final DietRecognitionProducer producer;

    public DietRecognitionRecoveryTask(DietRecognitionTaskMapper tasks, DietRecognitionTaskService service,
                                       DietRecognitionProducer producer) {
        this.tasks = tasks;
        this.service = service;
        this.producer = producer;
    }

    @Scheduled(fixedDelay = QUEUE_MONITOR_INTERVAL_MS)
    public void monitorBacklog() {
        var snapshot = tasks.queueSnapshot();
        if (snapshot.getPending() + snapshot.getQueued() >= QUEUE_ALERT_COUNT
                || snapshot.getOldestWaitingSeconds() >= QUEUE_ALERT_SECONDS) {
            log.warn("饮食识别积压：待投递={}, 已排队={}, 处理中={}, 最早待处理任务年龄={}秒",
                    snapshot.getPending(), snapshot.getQueued(), snapshot.getProcessing(), snapshot.getOldestWaitingSeconds());
        }
    }

    @Scheduled(fixedDelay = SCAN_INTERVAL_MS)
    public void recover() {
        for (DietRecognitionTask task : tasks.expired(SCAN_BATCH)) {
            ErrorCode reason = RecognitionStatusConstant.PROCESSING.equals(task.getStatus())
                    ? ErrorCode.RECOGNITION_TIMEOUT : ErrorCode.RECOGNITION_QUEUE_TIMEOUT;
            service.fail(task.getDeliveryId(), task.getStatus(), reason, true);
        }
        for (String taskId : tasks.dueTasks(SCAN_BATCH)) {
            try {
                producer.dispatch(taskId);
            } catch (RuntimeException ex) {
                log.warn("投递中断，留待下次恢复：taskId={}, type={}", taskId, ex.getClass().getSimpleName());
            }
        }
    }
}
