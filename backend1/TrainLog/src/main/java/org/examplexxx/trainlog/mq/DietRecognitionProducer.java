package org.examplexxx.trainlog.mq;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.constant.MealTypeConstant;
import org.examplexxx.trainlog.constant.MqConstant;
import org.examplexxx.trainlog.constant.RecognitionStatusConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.DietRecognitionDTO;
import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.examplexxx.trainlog.entity.DietRecognitionTask;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.examplexxx.trainlog.service.DietRecognitionTaskService;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

import static org.examplexxx.trainlog.constant.RecognitionConstant.*;

@Component
@Slf4j
public class DietRecognitionProducer {
    private final RabbitTemplate rabbitTemplate;
    private final DietRecognitionTaskMapper tasks;
    private final DietRecognitionTaskService service;

    public DietRecognitionProducer(RabbitTemplate rabbitTemplate, DietRecognitionTaskMapper tasks,
                                   DietRecognitionTaskService service) {
        this.rabbitTemplate = rabbitTemplate;
        this.tasks = tasks;
        this.service = service;
    }

    /** 任务与可恢复输入同时提交，进程在发消息前退出也能由扫描器补发。 */
    public String submit(DietRecognitionDTO dto) {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        return submitFor(userId, dto);
    }

    /** 管理员代上传：以指定用户身份创建识别任务。 */
    public String submitFor(Long userId, DietRecognitionDTO dto) {
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        if (dto == null || (!StringUtils.hasText(dto.getImageUrl()) && !StringUtils.hasText(dto.getImageBase64()))) {
            throw new BizException(ErrorCode.DIET_IMAGE_REQUIRED);
        }
        boolean url = StringUtils.hasText(dto.getImageUrl());
        String source = url ? dto.getImageUrl().trim() : dto.getImageBase64();
        if (url ? !(source.startsWith(HTTPS) || source.startsWith(HTTP)) : !source.startsWith(IMAGE_PREFIX)) {
            throw new BizException(ErrorCode.IMAGE_FORMAT_INVALID);
        }
        if (source.length() > MAX_IMAGE_LENGTH) {
            throw new BizException(ErrorCode.IMAGE_TOO_LARGE);
        }
        if (!StringUtils.hasText(dto.getMealType())) {
            throw new BizException(ErrorCode.MEAL_TYPE_REQUIRED);
        }
        String meal = dto.getMealType().trim().toUpperCase(Locale.ROOT);
        if (!MealTypeConstant.ALL.contains(meal)) {
            throw new BizException(ErrorCode.MEAL_TYPE_INVALID);
        }
        DietRecognitionTask task = new DietRecognitionTask();
        task.setTaskId(UUID.randomUUID().toString());
        task.setUserId(userId);
        task.setMealType(meal);
        task.setEatenDate(dto.getEatenDate() == null ? LocalDate.now() : dto.getEatenDate());
        // 新客户端提供请求编号；兼容旧客户端，对完全相同的识别输入去重。
        String requestId = dto.getRequestId();
        if (requestId != null && (requestId.isBlank() || requestId.length() > MAX_REQUEST_ID_LENGTH
                || !requestId.matches("[A-Za-z0-9._:-]+"))) throw new BizException(ErrorCode.RECOGNITION_REQUEST_ID_INVALID);
        task.setRequestId(sha256(requestId == null ? "source:" + meal + ":" + task.getEatenDate() + ":" + source : "request:" + requestId));
        task.setStatus(RecognitionStatusConstant.PENDING);
        return service.enqueue(task, source);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public void dispatch(String taskId) {
        String deliveryId = UUID.randomUUID().toString();
        if (tasks.reserve(taskId, deliveryId, QUEUE_TIMEOUT_SECONDS, MAX_ATTEMPTS) != 1) {
            return;
        }
        DietRecognitionMessageDTO message = new DietRecognitionMessageDTO();
        message.setTaskId(taskId);
        message.setDeliveryId(deliveryId);
        try {
            rabbitTemplate.convertAndSend(MqConstant.EXCHANGE, MqConstant.RECOGNITION_WORK_KEY, message, amqp -> {
                amqp.getMessageProperties().setHeader(DELIVERY_HEADER, deliveryId);
                amqp.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                return amqp;
            }, new CorrelationData(deliveryId));
        } catch (RuntimeException ex) {
            log.warn("识别消息发送失败：taskId={}, type={}", taskId, ex.getClass().getSimpleName());
            service.fail(deliveryId, RecognitionStatusConstant.QUEUED, ErrorCode.RECOGNITION_PUBLISH_FAILED, false);
        }
    }
}
