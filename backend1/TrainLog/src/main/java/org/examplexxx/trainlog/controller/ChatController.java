package org.examplexxx.trainlog.controller;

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
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /** 发送消息 */
    @PostMapping("/send")
    public Result<ChatMessageVO> send(@RequestBody ChatSendDTO dto) {
        return Result.success(chatService.send(dto));
    }

    /**
     * 会话消息，返回旧 -> 新。
     *
     * <p>翻历史：传 beforeId；轮询新消息：传 afterId（上一次最后一条的 id）。
     */
    @GetMapping("/history")
    public Result<List<ChatMessageVO>> history(@RequestParam Long friendId,
                                               @RequestParam(required = false) Long beforeId,
                                               @RequestParam(required = false) Long afterId,
                                               @RequestParam(defaultValue = "20") int size) {
        return Result.success(chatService.history(friendId, beforeId, afterId, size));
    }

    /** 明确确认已经读取的消息，不影响之后到达的消息。 */
    @PostMapping("/read")
    public Result<Integer> markRead(@RequestParam Long friendId, @RequestParam Long throughId) {
        return Result.success(chatService.markRead(friendId, throughId));
    }

    /** 未读消息数 */
    @GetMapping("/unread")
    public Result<Integer> unread() {
        return Result.success(chatService.unreadCount());
    }
}
