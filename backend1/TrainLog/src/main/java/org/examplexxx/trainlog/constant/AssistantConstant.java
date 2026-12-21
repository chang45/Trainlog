package org.examplexxx.trainlog.constant;

/** AI 助手并发、排队和恢复策略。 */
public final class AssistantConstant {
    private AssistantConstant() {}
    public static final int CORE_THREADS = 2;
    public static final int MAX_THREADS = 6;
    public static final int QUEUE_CAPACITY = 12;
    public static final int TASK_TIMEOUT_SECONDS = 120;
    public static final long RECOVERY_INTERVAL_MS = 15000;
    public static final int STREAM_THREADS = 16;
    public static final long STREAM_TIMEOUT_MS = 150000;
    public static final long STREAM_POLL_MS = 200;
    public static final long STREAM_HEARTBEAT_MS = 10000;
    public static final long STREAM_WRITE_INTERVAL_MS = 150;
    public static final String STREAM_MESSAGE_EVENT = "message";
}
