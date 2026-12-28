package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.AssistantMessage;
import org.examplexxx.trainlog.vo.AssistantConversationVO;

import java.util.List;

/**
 * AI 助手对话数据访问。SQL 在 resources/mapper/AssistantMessageMapper.xml。
 */
public interface AssistantMessageMapper {

    int insert(AssistantMessage message);

    /** 异步生成完成后写回内容与状态 */
    int updateContent(@Param("id") Long id,
                      @Param("content") String content,
                      @Param("status") String status);

    AssistantMessage findById(@Param("id") Long id);

    /** 最近 limit 条，按 id 倒序（新的在前） */
    List<AssistantMessage> findRecent(@Param("userId") Long userId, @Param("limit") int limit);

    List<AssistantMessage> findRecentCompleted(@Param("userId") Long userId, @Param("limit") int limit);

    int countPending(@Param("userId") Long userId);

    int expirePending(@Param("seconds") int seconds, @Param("content") String content);

    int deleteByUser(@Param("userId") Long userId);
    int insertConversation(@Param("userId") Long userId, @Param("conversation") AssistantConversationVO conversation);
    List<AssistantConversationVO> conversations(@Param("userId") Long userId);
    AssistantConversationVO conversation(@Param("userId") Long userId, @Param("id") Long id);
    int touchConversation(@Param("userId") Long userId, @Param("id") Long id, @Param("title") String title);
    List<AssistantMessage> conversationHistory(@Param("userId") Long userId, @Param("conversationId") Long conversationId, @Param("limit") int limit);
    List<AssistantMessage> conversationContext(@Param("userId") Long userId, @Param("conversationId") Long conversationId, @Param("beforeId") Long beforeId, @Param("limit") int limit);
    AssistantMessage previousQuestion(@Param("userId") Long userId, @Param("conversationId") Long conversationId, @Param("beforeId") Long beforeId);
    int stop(@Param("userId") Long userId, @Param("id") Long id);
    int supersede(@Param("userId") Long userId, @Param("id") Long id);
    int deleteConversationMessages(@Param("userId") Long userId, @Param("conversationId") Long conversationId);
    int deleteConversation(@Param("userId") Long userId, @Param("id") Long id);
}
