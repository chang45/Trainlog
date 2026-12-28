package org.examplexxx.trainlog.vo;

import lombok.Data;

/**
 * 提交 AI 提问后的返回：助手占位消息 id + 用户消息。
 */
@Data
public class AssistantChatResultVO {

    /** 助手回复的占位消息 id，前端用它轮询结果 */
    private Long messageId;

    private AssistantMessageVO userMessage;
}
