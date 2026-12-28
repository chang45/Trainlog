package org.examplexxx.trainlog.controller;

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
@RestController
@RequestMapping("/api/friends")
public class FriendController {

    private final FriendService friendService;

    public FriendController(FriendService friendService) {
        this.friendService = friendService;
    }

    /** 按用户名 / 昵称搜索用户 */
    @GetMapping("/search")
    public Result<List<UserSearchVO>> search(@RequestParam String keyword) {
        return Result.success(friendService.searchUsers(keyword));
    }

    /** 发送好友申请 */
    @PostMapping("/request")
    public Result<Void> request(@RequestBody FriendRequestDTO dto) {
        friendService.sendRequest(dto == null ? null : dto.getFriendId());
        return Result.<Void>success("好友申请已发送", null);
    }

    /** 接受好友申请 */
    @PostMapping("/accept")
    public Result<Void> accept(@RequestBody FriendRequestDTO dto) {
        friendService.accept(dto == null ? null : dto.getFriendId());
        return Result.<Void>success("已添加为好友", null);
    }

    /** 拒绝好友申请 */
    @PostMapping("/reject")
    public Result<Void> reject(@RequestBody FriendRequestDTO dto) {
        friendService.reject(dto == null ? null : dto.getFriendId());
        return Result.<Void>success("已拒绝", null);
    }

    /** 好友列表 */
    @GetMapping
    public Result<List<FriendVO>> list() {
        return Result.success(friendService.listFriends());
    }

    /** 我收到的待处理申请 */
    @GetMapping("/requests")
    public Result<List<FriendRequestVO>> requests() {
        return Result.success(friendService.listRequests());
    }

    /** 删除好友 */
    @DeleteMapping("/{friendId}")
    public Result<Void> delete(@PathVariable Long friendId) {
        friendService.deleteFriend(friendId);
        return Result.<Void>success("已删除好友", null);
    }
}
