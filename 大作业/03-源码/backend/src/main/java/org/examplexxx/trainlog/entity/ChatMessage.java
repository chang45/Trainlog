package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天消息，对应表 sys_chat_message。
 */
@Data
public class ChatMessage {

    private Long id;
    private String clientMessageId;

    /** 发送者 ID */
    private Long fromUserId;

    /** 接收者 ID */
    private Long toUserId;

    /** 消息内容（TEXT 为文本，IMAGE 为图片 URL） */
    private String content;

    /** TEXT / IMAGE */
    private String type;

    /** 接收者是否已读：0 未读，1 已读 */
    private Integer isRead;

    private LocalDateTime createdAt;
}
