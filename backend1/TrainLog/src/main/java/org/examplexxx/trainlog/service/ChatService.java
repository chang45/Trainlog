package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.ChatSendDTO;
import org.examplexxx.trainlog.vo.ChatMessageVO;

import java.util.List;

/**
 * 聊天服务。
 */
public interface ChatService {

    /** 发送消息（当前登录用户） */
    ChatMessageVO send(ChatSendDTO dto);

    /**
     * 指定发送者发送消息。
     *
     * <p>WebSocket 线程不经过 HTTP 拦截器，没有 BaseContext，需要显式传 fromUserId。
     */
    ChatMessageVO sendFrom(Long fromUserId, ChatSendDTO dto);

    /**
     * 会话消息，返回按时间正序（旧 -> 新）。
     *
     * @param beforeId 翻历史：拉 id 小于它的消息
     * @param afterId  轮询：拉 id 大于它的新消息
     */
    List<ChatMessageVO> history(Long friendId, Long beforeId, Long afterId, int size);

    /** 确认已经展示的消息游标。 */
    int markRead(Long friendId, Long throughId);

    /** 我的未读消息数 */
    int unreadCount();
}
