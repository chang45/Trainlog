package org.examplexxx.trainlog.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天消息。
 */
@Data
public class ChatMessageVO {

    private Long id;
    private String clientMessageId;

    private Long fromUserId;

    private Long toUserId;

    private String content;

    private String type;

    private Integer isRead;

    private LocalDateTime createdAt;

    /** 是不是当前用户发的（服务端判断，前端直接用来决定左右气泡） */
    private Boolean mine;
}
