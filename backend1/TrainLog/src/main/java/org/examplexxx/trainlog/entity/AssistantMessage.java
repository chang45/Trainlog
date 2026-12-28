package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 助手对话消息，对应表 sys_assistant_message。
 */
@Data
public class AssistantMessage {

    private Long id;

    private Long userId;
    private Long conversationId;

    /** USER / ASSISTANT */
    private String role;

    private String content;

    /** PENDING 生成中 / DONE 完成 / FAILED 失败 */
    private String status;

    private LocalDateTime createdAt;
}
