package org.examplexxx.trainlog.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理员只看任务信息，不返回图片、用户访问地址或底层异常。 */
@Data
public class RecognitionFailureVO {
    private String taskId;
    private Long userId;
    private String mealType;
    private int attemptCount;
    private int manualRetries;
    private String errorMessage;

    /** 识别成功后写入的饮食记录 id（成功列表用） */
    private Long recordId;
    private boolean retryable;
    private LocalDateTime updatedAt;
    private LocalDateTime dlqReceivedAt;
}
