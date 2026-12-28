package org.examplexxx.trainlog.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

import static org.examplexxx.trainlog.constant.RecognitionConstant.PROCESSING_HEARTBEAT_THREADS;
import static org.examplexxx.trainlog.constant.RecognitionConstant.PROCESSING_HEARTBEAT_THREAD_NAME;

@Configuration
public class RecognitionLeaseConfig {
    @Bean(destroyMethod = "shutdownNow")
    public ScheduledExecutorService recognitionLeaseScheduler() {
        return Executors.newScheduledThreadPool(PROCESSING_HEARTBEAT_THREADS, runnable -> {
            Thread thread = new Thread(runnable, PROCESSING_HEARTBEAT_THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        });
    }
}
