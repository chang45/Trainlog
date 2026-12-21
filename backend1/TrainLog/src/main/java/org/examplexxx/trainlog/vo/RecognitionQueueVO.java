package org.examplexxx.trainlog.vo;

import lombok.Data;

/** 饮食识别未完成任务快照（跨实例统一读取数据库状态）。 */
@Data
public class RecognitionQueueVO {
    private long pending;
    private long queued;
    private long processing;
    private long oldestWaitingSeconds;
}
