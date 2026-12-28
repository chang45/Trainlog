package org.examplexxx.trainlog.constant;

/** AI 助手并发、排队和恢复策略。 */
public final class AssistantConstant {
    private AssistantConstant() {}
    public static final int CORE_THREADS = 2;
    public static final int MAX_THREADS = 6;
    public static final int QUEUE_CAPACITY = 12;
    public static final int TASK_TIMEOUT_SECONDS = 120;
    public static final long RECOVERY_INTERVAL_MS = 15000;
}
