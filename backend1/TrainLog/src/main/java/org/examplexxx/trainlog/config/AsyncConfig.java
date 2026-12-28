package org.examplexxx.trainlog.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import org.examplexxx.trainlog.constant.AssistantConstant;
import org.examplexxx.trainlog.constant.TrainingCalorieConstant;

/**
 * 异步线程池配置。
 *
 * <p>操作日志写库用独立线程池：队列满时直接丢弃日志（DiscardPolicy），
 * 绝不阻塞或拖慢业务接口。
 */
@Configuration
public class AsyncConfig {

    /** 热量估算独占线程池；数据库保留待处理任务，不在内存中无限排队。 */
    @Bean("trainingCalorieExecutor")
    public Executor trainingCalorieExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(TrainingCalorieConstant.THREADS);
        executor.setMaxPoolSize(TrainingCalorieConstant.THREADS);
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("training-calorie-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }

    @Bean("operationLogExecutor")
    public ThreadPoolTaskExecutor operationLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("oplog-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        return executor;
    }

    /**
     * AI 助手异步生成线程池：大模型调用慢，放后台跑，不阻塞 HTTP 请求。
     * 队列满时明确拒绝，由业务层标记失败，避免 HTTP 线程执行模型调用。
     */
    @Bean("assistantExecutor")
    public Executor assistantExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(AssistantConstant.CORE_THREADS);
        executor.setMaxPoolSize(AssistantConstant.MAX_THREADS);
        executor.setQueueCapacity(AssistantConstant.QUEUE_CAPACITY);
        executor.setThreadNamePrefix("assistant-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }

    /** SSE 连接独立限流，慢客户端不会占用模型生成线程。 */
    @Bean("assistantStreamExecutor")
    public Executor assistantStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(AssistantConstant.STREAM_THREADS);
        executor.setMaxPoolSize(AssistantConstant.STREAM_THREADS);
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("assistant-sse-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
