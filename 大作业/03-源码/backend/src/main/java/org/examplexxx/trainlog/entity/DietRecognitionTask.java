package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 图片识别异步任务，对应表 diet_recognition_task。
 */
@Data
public class DietRecognitionTask {

    private Long id;

    private String taskId;
    private String requestId;

    private Long userId;

    private String mealType;

    /** PENDING / QUEUED / PROCESSING / SUCCESS / FAILED */
    private String status;

    /** 识别成功后自动写入的饮食记录 id */
    private Long recordId;

    private String errorMessage;

    private LocalDate eatenDate;
    private int attemptCount;
    private int manualRetries;
    private String deliveryId;
    private LocalDateTime nextRunAt;
    private LocalDateTime dlqReceivedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
