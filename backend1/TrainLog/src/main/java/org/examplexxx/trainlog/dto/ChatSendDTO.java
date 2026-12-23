package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 发送聊天消息。
 */
@Data
public class ChatSendDTO {
    /** 客户端生成，重发时沿用。 */
    @Schema(description = "客户端生成的消息编号，重试时保持不变")
    private String clientMessageId;

    /** 接收者用户 ID */
    @Schema(description = "接收消息的用户编号")
    private Long toUserId;

    /** 消息内容（TEXT 为文本，IMAGE 为图片 URL） */
    @Schema(description = "文字内容或图片地址")
    private String content;

    /** 消息类型：TEXT / IMAGE，默认 TEXT */
    @Schema(description = "消息类型，TEXT 表示文字，IMAGE 表示图片")
    private String type;
}
