package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.examplexxx.trainlog.vo.AssistantConversationVO;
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
@Tag(name = "AI 健身助手")
@SecurityRequirement(name = "loginToken")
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
    @Operation(summary = "向健身助手提问", description = "异步生成回答，先返回助手消息编号。用该编号订阅流式回复或查询生成状态。")
    @PostMapping("/chat")
    public Result<AssistantChatResultVO> chat(@RequestBody AssistantChatDTO dto) {
        checkAiRateLimit();
        return Result.success(assistantService.chatAsync(dto == null ? null : dto.getMessage(), dto == null ? null : dto.getConversationId()));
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
    @Operation(summary = "查询单条助手回复", description = "按消息编号获取当前内容及生成状态，适用于断线后恢复对话。")
    @GetMapping("/message/{id}")
    public Result<AssistantMessageVO> message(
            @Parameter(description = "助手消息编号") @PathVariable Long id) {
        return Result.success(assistantService.getMessage(id));
    }

    @Operation(summary = "订阅助手流式回复", description = "通过 SSE 持续接收指定消息的内容快照，直到生成完成或失败。")
    @GetMapping(value = "/stream/{id}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(
            @Parameter(description = "助手消息编号") @PathVariable Long id, HttpServletResponse response) {
        SseEmitter emitter = assistantService.streamMessage(id);
        response.setHeader("Cache-Control", "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");
        return emitter;
    }

    /** 最近对话（正序） */
    @Operation(summary = "查询最近的助手对话", description = "按时间从早到晚返回最近的对话，默认读取 20 条。")
    @GetMapping("/history")
    public Result<List<AssistantMessageVO>> history(
            @Parameter(description = "读取最近的消息条数") @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) Long conversationId) {
        return Result.success(assistantService.history(limit, conversationId));
    }

    /** 清空对话 */
    @Operation(summary = "清空我的助手对话", description = "清除当前用户与健身助手的对话历史，请确认后操作。")
    @DeleteMapping("/history")
    public Result<Void> clear(@RequestParam(required = false) Long conversationId) {
        assistantService.clear(conversationId);
        return Result.<Void>success("已清空对话", null);
    }

    @GetMapping("/conversations")
    public Result<List<AssistantConversationVO>> conversations() { return Result.success(assistantService.conversations()); }

    @PostMapping("/conversations")
    public Result<AssistantConversationVO> createConversation() { return Result.success(assistantService.createConversation()); }

    @DeleteMapping("/conversations/{id}")
    public Result<Void> deleteConversation(@PathVariable Long id) { assistantService.deleteConversation(id); return Result.success(null); }

    @PostMapping("/message/{id}/stop")
    public Result<AssistantMessageVO> stop(@PathVariable Long id) { return Result.success(assistantService.stop(id)); }

    @PostMapping("/message/{id}/retry")
    public Result<AssistantChatResultVO> retry(@PathVariable Long id) { checkAiRateLimit(); return Result.success(assistantService.retry(id)); }

    /** 数据概览（欢迎页卡片） */
    @Operation(summary = "查询助手首页数据概览", description = "汇总当前用户的健身数据，供助手欢迎页展示。")
    @GetMapping("/overview")
    public Result<AssistantOverviewVO> overview() {
        return Result.success(assistantService.overview());
    }
}
