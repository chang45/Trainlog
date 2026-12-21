package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.constant.ChatConcurrencyConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.ChatSendDTO;
import org.examplexxx.trainlog.entity.ChatMessage;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.UserFriend;
import org.examplexxx.trainlog.enums.ChatMessageType;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.enums.FriendStatus;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.ChatMessageMapper;
import org.examplexxx.trainlog.mapper.UserFriendMapper;
import org.examplexxx.trainlog.service.ChatService;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import org.examplexxx.trainlog.vo.ChatMessageVO;
import org.examplexxx.trainlog.websocket.ChatCommittedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class ChatServiceImpl implements ChatService {
    private static final int MAX_CONTENT_LENGTH = 2000;
    private static final int DEFAULT_HISTORY_SIZE = 20;
    private static final int MAX_HISTORY_SIZE = 100;
    private final ChatMessageMapper chatMessageMapper;
    private final UserFriendMapper userFriendMapper;
    private final AuthMapper authMapper;
    private final ApplicationEventPublisher events;

    public ChatServiceImpl(ChatMessageMapper chatMessageMapper, UserFriendMapper userFriendMapper,
                           AuthMapper authMapper, ApplicationEventPublisher events) {
        this.chatMessageMapper = chatMessageMapper;
        this.userFriendMapper = userFriendMapper;
        this.authMapper = authMapper;
        this.events = events;
    }

    @Override @Transactional
    public ChatMessageVO send(ChatSendDTO dto) { return sendFrom(currentUserId(), dto); }

    @Override @Transactional
    public ChatMessageVO sendFrom(Long fromUserId, ChatSendDTO dto) {
        if (fromUserId == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        if (dto == null || dto.getToUserId() == null) throw new BizException(ErrorCode.PARAM_MISSING, "toUserId");
        if (dto.getToUserId().equals(fromUserId)) throw new BizException(ErrorCode.CHAT_SELF);
        String clientId = dto.getClientMessageId();
        if (clientId == null || !clientId.matches(ChatConcurrencyConstant.CLIENT_ID_PATTERN))
            throw new BizException(ErrorCode.REQUEST_ID_INVALID);
        String content = dto.getContent();
        if (content == null || content.isBlank()) throw new BizException(ErrorCode.CHAT_CONTENT_REQUIRED);
        if (content.length() > MAX_CONTENT_LENGTH) throw new BizException(ErrorCode.CHAT_CONTENT_TOO_LONG);
        String normalized = normalizeType(dto.getType());
        // 与好友删除和反向发送使用相同用户锁顺序，保证提交顺序及关系检查一致。
        UserWriteLockUtil.lockPair(authMapper, fromUserId, dto.getToUserId());
        SysUser sender = authMapper.findById(fromUserId);
        if (sender == null || !Integer.valueOf(1).equals(sender.getEnabled()))
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        ChatMessage existing = chatMessageMapper.findByClientId(fromUserId, clientId);
        if (existing != null) {
            if (!Objects.equals(existing.getToUserId(), dto.getToUserId())
                    || !Objects.equals(existing.getContent(), content.trim())
                    || !Objects.equals(existing.getType(), normalized))
                throw new BizException(ErrorCode.CHAT_REQUEST_CONFLICT);
            return toVO(existing, fromUserId);
        }
        requireFriend(fromUserId, dto.getToUserId());
        ChatMessage message = new ChatMessage();
        message.setFromUserId(fromUserId);
        message.setToUserId(dto.getToUserId());
        message.setClientMessageId(clientId);
        message.setContent(content.trim());
        message.setType(normalized);
        message.setIsRead(0);
        chatMessageMapper.insert(message);
        ChatMessageVO saved = toVO(chatMessageMapper.findByClientId(fromUserId, clientId), fromUserId);
        // 仅新消息触发事件，事务回滚时绝不广播。
        events.publishEvent(new ChatCommittedEvent(saved));
        return saved;
    }

    @Override
    public List<ChatMessageVO> history(Long friendId, Long beforeId, Long afterId, int size) {
        Long me = currentUserId();
        if (friendId == null) throw new BizException(ErrorCode.PARAM_MISSING, "friendId");
        if ((beforeId != null && afterId != null) || (beforeId != null && beforeId <= 0)
                || (afterId != null && afterId < 0)) throw new BizException(ErrorCode.CHAT_CURSOR_INVALID);
        requireFriend(me, friendId);
        int limit = size <= 0 ? DEFAULT_HISTORY_SIZE : Math.min(size, MAX_HISTORY_SIZE);
        List<ChatMessage> messages = chatMessageMapper.findHistory(me, friendId, beforeId, afterId, limit);
        // 追赶新消息必须从最旧的未拉取记录开始，避免分页时跳过消息。
        if (afterId == null) Collections.reverse(messages);
        List<ChatMessageVO> result = new ArrayList<>();
        for (ChatMessage message : messages) result.add(toVO(message, me));
        return result;
    }

    @Override @Transactional
    public int markRead(Long friendId, Long throughId) {
        Long me = currentUserId();
        if (friendId == null || throughId == null || throughId <= 0)
            throw new BizException(ErrorCode.CHAT_CURSOR_INVALID);
        requireFriend(me, friendId);
        if (chatMessageMapper.existsInConversation(me, friendId, throughId) != 1)
            throw new BizException(ErrorCode.CHAT_CURSOR_INVALID);
        return chatMessageMapper.markRead(me, friendId, throughId);
    }

    @Override public int unreadCount() { return chatMessageMapper.countUnread(currentUserId()); }

    private void requireFriend(Long me, Long friendId) {
        UserFriend relation = userFriendMapper.findRelation(me, friendId);
        if (relation == null || !FriendStatus.ACCEPTED.name().equals(relation.getStatus()))
            throw new BizException(ErrorCode.NOT_FRIEND);
    }
    private String normalizeType(String type) {
        if (type == null || type.isBlank()) return ChatMessageType.TEXT.name();
        String value = type.trim().toUpperCase(Locale.ROOT);
        return ChatMessageType.IMAGE.name().equals(value) ? value : ChatMessageType.TEXT.name();
    }
    private ChatMessageVO toVO(ChatMessage message, Long userId) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setId(message.getId());
        vo.setClientMessageId(message.getClientMessageId());
        vo.setFromUserId(message.getFromUserId());
        vo.setToUserId(message.getToUserId());
        vo.setContent(message.getContent());
        vo.setType(message.getType());
        vo.setIsRead(message.getIsRead());
        vo.setCreatedAt(message.getCreatedAt());
        vo.setMine(userId.equals(message.getFromUserId()));
        return vo;
    }
    private Long currentUserId() {
        Long id = BaseContext.getCurrentId();
        if (id == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        return id;
    }
}
