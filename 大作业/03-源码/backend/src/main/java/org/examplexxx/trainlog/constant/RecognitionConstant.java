package org.examplexxx.trainlog.constant;

/** 饮食识别消息和恢复策略。 */
public final class RecognitionConstant {
    private RecognitionConstant() {}

    public static final int MAX_ATTEMPTS = 3;
    public static final int BACKOFF_SECONDS = 10;
    public static final int QUEUE_TIMEOUT_SECONDS = 300;
    public static final int PROCESSING_TIMEOUT_SECONDS = 180;
    public static final int PROCESSING_HEARTBEAT_SECONDS = 60;
    public static final int PROCESSING_HEARTBEAT_THREADS = 4;
    public static final String PROCESSING_HEARTBEAT_THREAD_NAME = "recognition-lease";
    public static final int SCAN_BATCH = 30;
    public static final long SCAN_INTERVAL_MS = 3000;
    public static final int PAGE_SIZE = 15;
    public static final int SOURCE_PART_SIZE = 512 * 1024;
    public static final int MAX_IMAGE_LENGTH = 8_000_000;
    public static final String IMAGE_PREFIX = "data:image/";
    public static final String HTTPS = "https://";
    public static final String HTTP = "http://";
    public static final String DELIVERY_HEADER = "recognitionDeliveryId";
    public static final int MAX_PENDING_PER_USER = 3;
    public static final int MAX_SUBMISSIONS_PER_MINUTE = 6;
    public static final int MAX_REQUEST_ID_LENGTH = 128;
    public static final int MAX_AI_CONCURRENT = 4;
    public static final int QUEUE_ALERT_COUNT = 100;
    public static final int QUEUE_ALERT_SECONDS = 300;
    public static final long QUEUE_MONITOR_INTERVAL_MS = 60000;
}
