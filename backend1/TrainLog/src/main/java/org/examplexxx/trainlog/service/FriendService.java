package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.vo.FriendRequestVO;
import org.examplexxx.trainlog.vo.FriendVO;
import org.examplexxx.trainlog.vo.UserSearchVO;

import java.util.List;

/**
 * 好友服务。
 */
public interface FriendService {

    /** 按用户名 / 昵称搜索用户 */
    List<UserSearchVO> searchUsers(String keyword);

    /** 发送好友申请（对方已申请过则直接成为好友） */
    void sendRequest(Long friendId);

    /** 接受好友申请 */
    void accept(Long requestUserId);

    /** 拒绝好友申请 */
    void reject(Long requestUserId);

    /** 好友列表 */
    List<FriendVO> listFriends();

    /** 我收到的待处理申请 */
    List<FriendRequestVO> listRequests();

    /** 删除好友 */
    void deleteFriend(Long friendId);
}
