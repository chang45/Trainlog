package org.examplexxx.trainlog.config;

import jakarta.annotation.PostConstruct;
import org.examplexxx.trainlog.constant.RecognitionConstant;
import org.examplexxx.trainlog.constant.RecognitionStatusConstant;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitReliabilityConfig {
    private final RabbitTemplate rabbitTemplate;
    private final DietRecognitionTaskService service;

    public RabbitReliabilityConfig(RabbitTemplate rabbitTemplate, DietRecognitionTaskService service) {
        this.rabbitTemplate = rabbitTemplate;
        this.service = service;
    }

    @PostConstruct
    public void initCallbacks() {
        // 仅允许本轮还未被领取的投递失败。过期回调和重复回调都不会覆盖新状态。
        rabbitTemplate.setConfirmCallback((data, ack, cause) -> {
            if (!ack && data != null) {
                onFailure(data.getId());
            }
        });
        rabbitTemplate.setReturnsCallback(returned -> {
            Object header = returned.getMessage().getMessageProperties().getHeader(RecognitionConstant.DELIVERY_HEADER);
            if (header instanceof String deliveryId) {
                onFailure(deliveryId);
            }
        });
    }

    private void onFailure(String deliveryId) {
        service.fail(deliveryId, RecognitionStatusConstant.QUEUED, ErrorCode.RECOGNITION_PUBLISH_FAILED, false);
    }
}
