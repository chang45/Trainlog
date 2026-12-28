package org.examplexxx.trainlog.constant;

public final class TrainingCalorieConstant {
    private TrainingCalorieConstant() {}

    public static final String PENDING = "PENDING";
    public static final String PROCESSING = "PROCESSING";
    public static final String READY = "READY";
    public static final String FAILED = "FAILED";
    public static final String MANUAL = "MANUAL";
    public static final int MAX_ATTEMPTS = 3;
    public static final int THREADS = 2;
    public static final int BATCH_SIZE = 8;
    public static final int LEASE_SECONDS = 300;
    public static final int RETRY_SECONDS = 15;
    public static final long SCAN_INTERVAL_MS = 2_000L;
}
