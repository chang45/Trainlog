package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.vo.AssistantChatResultVO;
import org.examplexxx.trainlog.vo.AssistantConversationVO;
import org.examplexxx.trainlog.vo.AssistantMessageVO;
import org.examplexxx.trainlog.vo.AssistantOverviewVO;

import java.util.List;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 健身 AI 小助手。
 */
public interface AssistantService {

    /**
     * 提交提问（异步）。
     *
     * <p>立即返回助手占位消息 id，后台线程调大模型生成，前端轮询 getMessage。
     */
    AssistantChatResultVO chatAsync(String message, Long conversationId);

    /** 查单条消息（轮询生成结果） */
    AssistantMessageVO getMessage(Long id);

    /** 实时推送助手消息快照，支持断线后重新订阅。 */
    SseEmitter streamMessage(Long id);

    /** 最近对话（正序） */
    List<AssistantMessageVO> history(int limit, Long conversationId);

    /** 清空当前用户的对话 */
    void clear(Long conversationId);
    List<AssistantConversationVO> conversations();
    AssistantConversationVO createConversation();
    void deleteConversation(Long id);
    AssistantMessageVO stop(Long id);
    AssistantChatResultVO retry(Long id);

    /** 数据概览（欢迎页卡片） */
    AssistantOverviewVO overview();
}
