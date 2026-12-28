package org.examplexxx.trainlog.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.entity.OperationLog;
import org.examplexxx.trainlog.mapper.OperationLogMapper;
import org.examplexxx.trainlog.service.OperationLogService;
import org.examplexxx.trainlog.vo.OperationLogMetricsVO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

@Service
@Slf4j
public class OperationLogServiceImpl implements OperationLogService {
    private final OperationLogMapper mapper;
    private final ThreadPoolTaskExecutor executor;
    private final LongAdder submitted = new LongAdder(), persisted = new LongAdder(),
            rejected = new LongAdder(), writeFailed = new LongAdder();
    private final AtomicLong lastLoss = new AtomicLong();
    public OperationLogServiceImpl(OperationLogMapper mapper,
                                   @Qualifier("operationLogExecutor") ThreadPoolTaskExecutor executor) {
        this.mapper = mapper; this.executor = executor;
    }
    @Override public void saveAsync(OperationLog entry) {
        submitted.increment();
        try {
            executor.execute(() -> {
                try { mapper.insert(entry); persisted.increment(); }
                catch (Exception e) { writeFailed.increment(); }
            });
        } catch (RuntimeException e) { rejected.increment(); }
    }
    @Override public OperationLogMetricsVO metrics() {
        var pool = executor.getThreadPoolExecutor();
        return new OperationLogMetricsVO(submitted.sum(), persisted.sum(), rejected.sum(), writeFailed.sum(),
                pool.getActiveCount(), pool.getQueue().size(), executor.getQueueCapacity());
    }
    @Scheduled(fixedDelay = 60000)
    public void reportLoss() {
        long total = rejected.sum() + writeFailed.sum(), previous = lastLoss.getAndSet(total);
        if (total > previous) log.warn("Operation log lost {} entries; rejected={}, writeFailed={}",
                total - previous, rejected.sum(), writeFailed.sum());
    }
}
