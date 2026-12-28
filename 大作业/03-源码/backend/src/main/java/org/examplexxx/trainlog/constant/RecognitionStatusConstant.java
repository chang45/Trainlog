package org.examplexxx.trainlog.constant;

/**
 * 饮食识别异步任务状态。
 */
public final class RecognitionStatusConstant {

    private RecognitionStatusConstant() {
    }

    /** 等待投递或退避重试 */
    public static final String PENDING = "PENDING";

    /** 本轮已预留投递编号，等待消费者领取 */
    public static final String QUEUED = "QUEUED";

    /** 识别中：消费者已领取任务 */
    public static final String PROCESSING = "PROCESSING";

    /** 识别成功 */
    public static final String SUCCESS = "SUCCESS";

    /** 识别失败 */
    public static final String FAILED = "FAILED";
}
