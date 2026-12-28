package org.examplexxx.trainlog.websocket;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * WebSocket 消息体（JSON）。
 *
 * <p>客户端 -> 服务端：{ "type": "CHAT", "toUserId": 2, "content": "你好", "messageType": "TEXT" }
 * <p>服务端 -> 客户端：ACK（发送成功回执）、CHAT（收到新消息）、ERROR（错误）。
 */
@Data
public class WebSocketMessage {

    /** CHAT / ACK / ERROR */
    private String type;

    /** 消息 ID（服务端返回时） */
    private Long id;
    private String clientMessageId;

    private Long fromUserId;

    private Long toUserId;

    private String content;

    /** TEXT / IMAGE */
    private String messageType;

    private LocalDateTime createdAt;

    /** 是不是当前用户发的（服务端判断） */
    private Boolean mine;

    /** 错误信息（ERROR 时使用） */
    private String message;
    private Integer code;
}
