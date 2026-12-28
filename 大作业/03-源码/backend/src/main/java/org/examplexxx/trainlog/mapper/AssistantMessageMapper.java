package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.AssistantMessage;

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
}
