package org.examplexxx.trainlog.mq;

import org.examplexxx.trainlog.constant.MqConstant;
import org.examplexxx.trainlog.constant.RecognitionStatusConstant;
import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 死信由数据库留档，管理端查库；不把已完成任务重新改为失败。 */
@Component
public class DietRecognitionDlqConsumer {
    private final DietRecognitionTaskMapper tasks;
    private final DietRecognitionTaskService service;

    public DietRecognitionDlqConsumer(DietRecognitionTaskMapper tasks, DietRecognitionTaskService service) {
        this.tasks = tasks;
        this.service = service;
    }

    @RabbitListener(queues = {MqConstant.RECOGNITION_DEAD_QUEUE, MqConstant.DEAD_LETTER_QUEUE})
    public void handle(DietRecognitionMessageDTO message) {
        if (message == null || !StringUtils.hasText(message.getTaskId())) {
            return;
        }
        String deliveryId = message.getDeliveryId();
        if (!StringUtils.hasText(deliveryId)) {
            service.adoptLegacy(message, true);
            return;
        }
        // 领取前的基础设施异常也走同一套有界重试；已领取的任务由租约负责恢复。
        service.fail(deliveryId, RecognitionStatusConstant.QUEUED, ErrorCode.RECOGNITION_PUBLISH_FAILED, false);
        tasks.noteDeadLetter(message.getTaskId(), deliveryId);
    }
}
