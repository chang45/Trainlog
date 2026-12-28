package org.examplexxx.trainlog.mq;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.constant.MqConstant;
import org.examplexxx.trainlog.constant.RecognitionStatusConstant;
import org.examplexxx.trainlog.dto.DietRecognitionDTO;
import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.examplexxx.trainlog.entity.DietRecognitionTask;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.examplexxx.trainlog.service.DietRecognitionService;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.examplexxx.trainlog.vo.DietRecognitionVO;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.concurrent.ScheduledFuture;

import static org.examplexxx.trainlog.constant.RecognitionConstant.*;

@Component
@Slf4j
public class DietRecognitionConsumer {
    private final DietRecognitionTaskMapper tasks;
    private final DietRecognitionService recognition;
    private final DietRecognitionTaskService service;
    private final DietRecognitionLeaseManager leaseManager;

    public DietRecognitionConsumer(DietRecognitionTaskMapper tasks, DietRecognitionService recognition,
                                   DietRecognitionTaskService service, DietRecognitionLeaseManager leaseManager) {
        this.tasks = tasks;
        this.recognition = recognition;
        this.service = service;
        this.leaseManager = leaseManager;
    }

    @RabbitListener(queues = {MqConstant.RECOGNITION_WORK_QUEUE, MqConstant.DIET_RECOGNITION_QUEUE})
    public void handle(DietRecognitionMessageDTO message) {
        if (message == null || !StringUtils.hasText(message.getTaskId())) {
            return;
        }
        String taskId = message.getTaskId();
        String deliveryId = message.getDeliveryId();
        if (!StringUtils.hasText(deliveryId)) {
            service.adoptLegacy(message, false);
            return;
        }
        if (tasks.claim(taskId, deliveryId, PROCESSING_TIMEOUT_SECONDS) != 1) {
            return;
        }
        DietRecognitionTask task = tasks.findByTaskId(taskId);
        if (task == null || !deliveryId.equals(task.getDeliveryId())) {
            return;
        }
        ErrorCode reason = ErrorCode.AI_RECOGNITION_FAILED_RETRY;
        ScheduledFuture<?> lease = null;
        try {
            lease = leaseManager.start(taskId, deliveryId);
            String source = String.join("", tasks.readParts(taskId));
            if (source.isEmpty()) {
                reason = ErrorCode.RECOGNITION_INPUT_MISSING;
                throw new BizException(reason);
            }
            DietRecognitionDTO request = new DietRecognitionDTO();
            request.setMealType(task.getMealType());
            if (source.startsWith(IMAGE_PREFIX)) {
                request.setImageBase64(source);
            } else {
                request.setImageUrl(source);
            }
            // 耗时的模型请求不持有事务或行锁。
            DietRecognitionVO result = recognition.recognize(request);
            reason = ErrorCode.RECOGNITION_WRITE_FAILED;
            service.complete(taskId, deliveryId, result);
        } catch (RuntimeException ex) {
            log.warn("识别处理失败：taskId={}, attempt={}, type={}",
                    taskId, task.getAttemptCount(), ex.getClass().getSimpleName());
            boolean changed = service.fail(deliveryId, RecognitionStatusConstant.PROCESSING, reason, false);
            if (changed && task.getAttemptCount() >= MAX_ATTEMPTS) {
                throw new AmqpRejectAndDontRequeueException(reason.getMessage());
            }
        } finally {
            if (lease != null) {
                lease.cancel(false);
            }
        }
    }
}
