package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.UserFriend;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.enums.FriendStatus;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.ChatMessageMapper;
import org.examplexxx.trainlog.mapper.UserFriendMapper;
import org.examplexxx.trainlog.service.FriendService;
import org.examplexxx.trainlog.vo.FriendRequestVO;
import org.examplexxx.trainlog.vo.FriendVO;
import org.examplexxx.trainlog.vo.UnreadCountVO;
import org.examplexxx.trainlog.vo.UserSearchVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class FriendServiceImpl implements FriendService {

    /** 搜索最多返回 20 个用户 */
    private static final int SEARCH_LIMIT = 20;

    /** 未建立关系 */
    private static final String RELATION_NONE = "NONE";

    private final UserFriendMapper userFriendMapper;
    private final AuthMapper authMapper;
    private final ChatMessageMapper chatMessageMapper;

    public FriendServiceImpl(UserFriendMapper userFriendMapper,
                             AuthMapper authMapper,
                             ChatMessageMapper chatMessageMapper) {
        this.userFriendMapper = userFriendMapper;
        this.authMapper = authMapper;
        this.chatMessageMapper = chatMessageMapper;
    }

    @Override
    public List<UserSearchVO> searchUsers(String keyword) {
        Long me = currentUserId();
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        List<SysUser> users = authMapper.searchUsers(keyword.trim(), me, SEARCH_LIMIT);
        List<UserSearchVO> result = new ArrayList<>();
        for (SysUser user : users) {
            UserSearchVO vo = new UserSearchVO();
            vo.setId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            UserFriend relation = userFriendMapper.findRelation(me, user.getId());
            vo.setRelation(relation == null ? RELATION_NONE : relation.getStatus());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional
    public void sendRequest(Long friendId) {
        Long me = currentUserId();
        if (friendId == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "friendId");
        }
        if (friendId.equals(me)) {
            throw new BizException(ErrorCode.CANNOT_ADD_SELF);
        }
        // 两个方向的申请共用同一组行锁，避免同时插入两条关系。
        try {
            UserWriteLockUtil.lockPair(authMapper, me, friendId);
        } catch (BizException e) {
            throw new BizException(ErrorCode.FRIEND_USER_NOT_FOUND);
        }

        UserFriend relation = userFriendMapper.findRelation(me, friendId);
        if (relation != null) {
            if (FriendStatus.ACCEPTED.name().equals(relation.getStatus())) {
                throw new BizException(ErrorCode.ALREADY_FRIEND);
            }
            if (FriendStatus.PENDING.name().equals(relation.getStatus())) {
                // 对方已经申请过我：直接接受，双向成为好友
                if (relation.getFriendId().equals(me)) {
                    changePending(relation, FriendStatus.ACCEPTED);
                    return;
                }
                throw new BizException(ErrorCode.FRIEND_REQUEST_EXISTS);
            }
            // 曾被拒绝：重新发起申请
            if (userFriendMapper.reopen(relation.getId(), me, friendId) != 1)
                throw new BizException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
            return;
        }

        UserFriend newRelation = new UserFriend();
        newRelation.setUserId(me);
        newRelation.setFriendId(friendId);
        newRelation.setStatus(FriendStatus.PENDING.name());
        LocalDateTime now = LocalDateTime.now();
        newRelation.setCreatedAt(now);
        newRelation.setUpdatedAt(now);
        userFriendMapper.insert(newRelation);
    }

    @Override
    @Transactional
    public void accept(Long requestUserId) {
        Long me = currentUserId();
        UserFriend relation = requirePendingRequest(me, requestUserId);
        changePending(relation, FriendStatus.ACCEPTED);
    }

    @Override
    @Transactional
    public void reject(Long requestUserId) {
        Long me = currentUserId();
        UserFriend relation = requirePendingRequest(me, requestUserId);
        changePending(relation, FriendStatus.REJECTED);
    }

    private void changePending(UserFriend relation, FriendStatus status) {
        if (userFriendMapper.updateStatus(relation.getId(), FriendStatus.PENDING.name(), status.name()) != 1)
            throw new BizException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
    }

    @Override
    public List<FriendVO> listFriends() {
        Long me = currentUserId();
        List<UserFriend> relations = userFriendMapper.findAcceptedFriends(me);

        // 一次性查出所有好友的未读数，避免每个好友查一次库
        Map<Long, Integer> unreadMap = new HashMap<>();
        for (UnreadCountVO item : chatMessageMapper.countUnreadGroupByFriend(me)) {
            unreadMap.put(item.getFriendId(), item.getUnreadCount());
        }

        List<FriendVO> result = new ArrayList<>();
        for (UserFriend relation : relations) {
            Long friendId = relation.getUserId().equals(me)
                    ? relation.getFriendId()
                    : relation.getUserId();
            SysUser user = authMapper.findById(friendId);
            if (user == null) {
                continue;
            }
            FriendVO vo = new FriendVO();
            vo.setId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            vo.setUnreadCount(unreadMap.getOrDefault(user.getId(), 0));
            result.add(vo);
        }
        return result;
    }

    @Override
    public List<FriendRequestVO> listRequests() {
        Long me = currentUserId();
        List<UserFriend> relations = userFriendMapper.findPendingRequests(me);
        List<FriendRequestVO> result = new ArrayList<>();
        for (UserFriend relation : relations) {
            SysUser user = authMapper.findById(relation.getUserId());
            if (user == null) {
                continue;
            }
            FriendRequestVO vo = new FriendRequestVO();
            vo.setId(relation.getId());
            vo.setUserId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            vo.setCreatedAt(relation.getCreatedAt());
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional
    public void deleteFriend(Long friendId) {
        Long me = currentUserId();
        if (friendId == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "friendId");
        }
        UserWriteLockUtil.lockPair(authMapper, me, friendId);
        int deleted = userFriendMapper.deleteRelation(me, friendId);
        if (deleted == 0) {
            throw new BizException(ErrorCode.NOT_FRIEND);
        }
    }

    /**
     * 校验「对方发给我的、待处理」的好友申请。
     */
    private UserFriend requirePendingRequest(Long me, Long requestUserId) {
        if (requestUserId == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "userId");
        }
        UserWriteLockUtil.lockPair(authMapper, me, requestUserId);
        UserFriend relation = userFriendMapper.findRelation(me, requestUserId);
        if (relation == null
                || !FriendStatus.PENDING.name().equals(relation.getStatus())
                || !relation.getFriendId().equals(me)) {
            throw new BizException(ErrorCode.FRIEND_REQUEST_NOT_FOUND);
        }
        return relation;
    }

    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        return userId;
    }
}
