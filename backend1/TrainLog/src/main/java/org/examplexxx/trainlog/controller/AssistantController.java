package org.examplexxx.trainlog.controller;

import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.AssistantChatDTO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.AssistantService;
import org.examplexxx.trainlog.utils.RedisRateLimiterUtil;
import org.examplexxx.trainlog.vo.AssistantChatResultVO;
import org.examplexxx.trainlog.vo.AssistantMessageVO;
import org.examplexxx.trainlog.vo.AssistantOverviewVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import jakarta.servlet.http.HttpServletResponse;

import java.time.Duration;
import java.util.List;

/**
 * 健身 AI 小助手接口。
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    /** 每用户每分钟最多 10 次提问 */
    private static final int AI_RATE_LIMIT_PER_MINUTE = 10;

    private final AssistantService assistantService;
    private final RedisRateLimiterUtil redisRateLimiterUtil;

    public AssistantController(AssistantService assistantService,
                               RedisRateLimiterUtil redisRateLimiterUtil) {
        this.assistantService = assistantService;
        this.redisRateLimiterUtil = redisRateLimiterUtil;
    }

    /**
     * 提问（异步）：立即返回助手占位消息 id。
     *
     * <p>前端拿 messageId 订阅流式消息，直到 status 变成 DONE / FAILED。
     */
    @PostMapping("/chat")
    public Result<AssistantChatResultVO> chat(@RequestBody AssistantChatDTO dto) {
        checkAiRateLimit();
        return Result.success(assistantService.chatAsync(dto == null ? null : dto.getMessage()));
    }

    private void checkAiRateLimit() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        boolean allowed = redisRateLimiterUtil.allow(
                RedisKeyConstant.AI_RATE_LIMIT + userId,
                AI_RATE_LIMIT_PER_MINUTE,
                Duration.ofMinutes(1));
        if (!allowed) {
            throw new BizException(ErrorCode.AI_RATE_LIMITED);
        }
    }

    /** 查单条消息（轮询生成结果） */
    @GetMapping("/message/{id}")
    public Result<AssistantMessageVO> message(@PathVariable Long id) {
        return Result.success(assistantService.getMessage(id));
    }

    @GetMapping(value = "/stream/{id}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable Long id, HttpServletResponse response) {
        SseEmitter emitter = assistantService.streamMessage(id);
        response.setHeader("Cache-Control", "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");
        return emitter;
    }

    /** 最近对话（正序） */
    @GetMapping("/history")
    public Result<List<AssistantMessageVO>> history(@RequestParam(defaultValue = "20") int limit) {
        return Result.success(assistantService.history(limit));
    }

    /** 清空对话 */
    @DeleteMapping("/history")
    public Result<Void> clear() {
        assistantService.clear();
        return Result.<Void>success("已清空对话", null);
    }

    /** 数据概览（欢迎页卡片） */
    @GetMapping("/overview")
    public Result<AssistantOverviewVO> overview() {
        return Result.success(assistantService.overview());
    }
}
