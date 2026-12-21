package org.examplexxx.trainlog.task;

import org.examplexxx.trainlog.constant.AssistantConstant;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.mapper.AssistantMessageMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 实例重启或模型超时后，回收未完成占位任务；迟到结果无法覆盖终态。 */
@Component
public class AssistantRecoveryTask {
    private final AssistantMessageMapper messages;

    public AssistantRecoveryTask(AssistantMessageMapper messages) { this.messages = messages; }

    @Scheduled(fixedDelay = AssistantConstant.RECOVERY_INTERVAL_MS)
    public void recover() {
        messages.expirePending(AssistantConstant.TASK_TIMEOUT_SECONDS, ErrorCode.AI_GENERATION_TIMEOUT.getMessage());
    }
}
