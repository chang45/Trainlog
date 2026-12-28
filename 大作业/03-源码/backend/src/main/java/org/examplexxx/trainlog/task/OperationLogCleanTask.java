package org.examplexxx.trainlog.task;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.mapper.OperationLogMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 操作日志清理任务。
 *
 * <p>每周一凌晨 3 点清理过期日志，默认保留最近 7 天。
 * 保留天数可通过 trainlog.operation-log.keep-days 配置。
 */
@Component
@Slf4j
public class OperationLogCleanTask {

    private final OperationLogMapper operationLogMapper;

    /** 保留天数，默认 7 天 */
    @Value("${trainlog.operation-log.keep-days:7}")
    private int keepDays;

    public OperationLogCleanTask(OperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    /** 每周一 03:00 执行 */
    @Scheduled(cron = "0 0 3 ? * MON")
    public void cleanOldLogs() {
        LocalDateTime before = LocalDateTime.now().minusDays(keepDays);
        try {
            int deleted = operationLogMapper.deleteBefore(before);
            log.info("操作日志清理完成：删除 {} 条（保留最近 {} 天）", deleted, keepDays);
        } catch (Exception e) {
            log.warn("操作日志清理失败：{}", e.getMessage());
        }
    }
}
