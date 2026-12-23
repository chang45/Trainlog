package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.dto.FriendRequestDTO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.FriendService;
import org.examplexxx.trainlog.vo.FriendRequestVO;
import org.examplexxx.trainlog.vo.FriendVO;
import org.examplexxx.trainlog.vo.UserSearchVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 好友接口。
 */
@Tag(name = "好友与申请")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/friends")
public class FriendController {

    private final FriendService friendService;

    public FriendController(FriendService friendService) {
        this.friendService = friendService;
    }

    /** 按用户名 / 昵称搜索用户 */
    @Operation(summary = "搜索可添加的用户", description = "输入关键词查找用户，使用目标用户编号发起好友申请。")
    @GetMapping("/search")
    public Result<List<UserSearchVO>> search(
            @Parameter(description = "搜索关键词") @RequestParam String keyword) {
        return Result.success(friendService.searchUsers(keyword));
    }

    /** 发送好友申请 */
    @Operation(summary = "发送好友申请", description = "向 friendId 指定的用户发送添加好友请求。")
    @PostMapping("/request")
    public Result<Void> request(@RequestBody FriendRequestDTO dto) {
        friendService.sendRequest(dto == null ? null : dto.getFriendId());
        return Result.<Void>success("好友申请已发送", null);
    }

    /** 接受好友申请 */
    @Operation(summary = "接受好友申请", description = "传入申请人的用户编号，确认后建立好友关系。")
    @PostMapping("/accept")
    public Result<Void> accept(@RequestBody FriendRequestDTO dto) {
        friendService.accept(dto == null ? null : dto.getFriendId());
        return Result.<Void>success("已添加为好友", null);
    }

    /** 拒绝好友申请 */
    @Operation(summary = "拒绝好友申请", description = "传入申请人的用户编号，拒绝待处理的好友请求。")
    @PostMapping("/reject")
    public Result<Void> reject(@RequestBody FriendRequestDTO dto) {
        friendService.reject(dto == null ? null : dto.getFriendId());
        return Result.<Void>success("已拒绝", null);
    }

    /** 好友列表 */
    @Operation(summary = "查看我的好友列表", description = "查询当前账号已建立好友关系的用户。")
    @GetMapping
    public Result<List<FriendVO>> list() {
        return Result.success(friendService.listFriends());
    }

    /** 我收到的待处理申请 */
    @Operation(summary = "查看收到的好友申请", description = "列出其他用户发给我的待处理申请。")
    @GetMapping("/requests")
    public Result<List<FriendRequestVO>> requests() {
        return Result.success(friendService.listRequests());
    }

    /** 删除好友 */
    @Operation(summary = "删除好友", description = "根据对方的用户编号解除好友关系。")
    @DeleteMapping("/{friendId}")
    public Result<Void> delete(
            @Parameter(description = "好友的用户编号") @PathVariable Long friendId) {
        friendService.deleteFriend(friendId);
        return Result.<Void>success("已删除好友", null);
    }
}
