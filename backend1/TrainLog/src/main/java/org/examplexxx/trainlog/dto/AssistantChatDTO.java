package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * AI 助手提问。
 */
@Data
public class AssistantChatDTO {

    @Schema(description = "向健身助手提出的问题")
    private String message;
    private Long conversationId;
}
