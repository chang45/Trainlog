package org.examplexxx.trainlog.vo;

public record OperationLogMetricsVO(long submitted, long persisted, long rejected, long writeFailed,
                                    int active, int queued, int queueCapacity) {}
