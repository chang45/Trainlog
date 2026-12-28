package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.ChatMessage;
import org.examplexxx.trainlog.vo.UnreadCountVO;

import java.util.List;

/**
 * 聊天消息数据访问。SQL 在 resources/mapper/ChatMessageMapper.xml。
 */
public interface ChatMessageMapper {

    int insert(ChatMessage message);
    ChatMessage findByClientId(@Param("fromUserId") Long fromUserId, @Param("clientMessageId") String clientMessageId);
    int existsInConversation(@Param("userId") Long userId, @Param("friendId") Long friendId, @Param("id") Long id);

    /**
     * 两人之间的消息。
     *
     * @param beforeId 拉更旧的消息（id &lt; beforeId），翻历史用
     * @param afterId  拉更新的消息（id &gt; afterId），轮询用
     */
    List<ChatMessage> findHistory(@Param("userId") Long userId,
                                  @Param("friendId") Long friendId,
                                  @Param("beforeId") Long beforeId,
                                  @Param("afterId") Long afterId,
                                  @Param("size") int size);

    /** 我的未读消息数 */
    int countUnread(@Param("userId") Long userId);

    /** 按好友分组统计未读数（用于好友列表徽标） */
    List<UnreadCountVO> countUnreadGroupByFriend(@Param("userId") Long userId);

    /** 把某好友发给我的消息标记为已读 */
    int markRead(@Param("userId") Long userId, @Param("friendId") Long friendId, @Param("throughId") Long throughId);
}
