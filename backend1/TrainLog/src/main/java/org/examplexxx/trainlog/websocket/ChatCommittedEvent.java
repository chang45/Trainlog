package org.examplexxx.trainlog.websocket;

import org.examplexxx.trainlog.vo.ChatMessageVO;

/** 已写入事务的消息，提交后才推送。 */
public record ChatCommittedEvent(ChatMessageVO message) {}
