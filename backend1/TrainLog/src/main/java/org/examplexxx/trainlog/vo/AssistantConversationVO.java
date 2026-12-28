package org.examplexxx.trainlog.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class AssistantConversationVO {
    private Long id;
    private String title;
    private LocalDateTime updatedAt;
    private Long pendingMessageId;
}
