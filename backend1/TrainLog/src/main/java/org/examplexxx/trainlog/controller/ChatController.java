package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.dto.ChatSendDTO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.ChatService;
import org.examplexxx.trainlog.vo.ChatMessageVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 聊天接口（HTTP 版，前端轮询 /history 拉取新消息）。
 */
@Tag(name = "好友私聊")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /** 发送消息 */
    @Operation(summary = "发送私聊消息", description = "向好友发送文字或图片。重试时沿用同一 clientMessageId，防止重复发送。")
    @PostMapping("/send")
    public Result<ChatMessageVO> send(@RequestBody ChatSendDTO dto) {
        return Result.success(chatService.send(dto));
    }

    /**
     * 会话消息，返回旧 -> 新。
     *
     * <p>翻历史：传 beforeId；轮询新消息：传 afterId（上一次最后一条的 id）。
     */
    @Operation(summary = "查询会话历史或补拉新消息", description = "使用 beforeId 向前翻页，或用 afterId 补拉新消息。结果按时间从早到晚排列。")
    @GetMapping("/history")
    public Result<List<ChatMessageVO>> history(
            @Parameter(description = "好友的用户编号") @RequestParam Long friendId,
            @Parameter(description = "查询此消息之前的历史记录") @RequestParam(required = false) Long beforeId,
            @Parameter(description = "查询此消息之后的新记录") @RequestParam(required = false) Long afterId,
            @Parameter(description = "每次读取的消息条数") @RequestParam(defaultValue = "20") int size) {
        return Result.success(chatService.history(friendId, beforeId, afterId, size));
    }

    /** 明确确认已经读取的消息，不影响之后到达的消息。 */
    @Operation(summary = "标记会话消息已读", description = "将已读位置更新至 throughId，不影响此后到达的消息。")
    @PostMapping("/read")
    public Result<Integer> markRead(
            @Parameter(description = "好友的用户编号") @RequestParam Long friendId,
            @Parameter(description = "已读截止消息编号，包含该条消息") @RequestParam Long throughId) {
        return Result.success(chatService.markRead(friendId, throughId));
    }

    /** 未读消息数 */
    @Operation(summary = "查询我的未读消息总数", description = "汇总当前账号收到但尚未标记为已读的好友消息。")
    @GetMapping("/unread")
    public Result<Integer> unread() {
        return Result.success(chatService.unreadCount());
    }
}
