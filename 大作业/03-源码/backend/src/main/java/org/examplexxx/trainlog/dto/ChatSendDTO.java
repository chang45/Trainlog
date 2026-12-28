package org.examplexxx.trainlog.dto;

import lombok.Data;

/**
 * 发送聊天消息。
 */
@Data
public class ChatSendDTO {
    /** 客户端生成，重发时沿用。 */
    private String clientMessageId;

    /** 接收者用户 ID */
    private Long toUserId;

    /** 消息内容（TEXT 为文本，IMAGE 为图片 URL） */
    private String content;

    /** 消息类型：TEXT / IMAGE，默认 TEXT */
    private String type;
}
