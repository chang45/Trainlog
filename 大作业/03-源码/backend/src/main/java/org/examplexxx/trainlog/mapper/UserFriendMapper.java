package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.UserFriend;

import java.util.List;

/**
 * 好友关系数据访问。SQL 在 resources/mapper/UserFriendMapper.xml。
 */
public interface UserFriendMapper {

    /** 查询两人之间的好友关系（双向，取一条） */
    UserFriend findRelation(@Param("userId") Long userId, @Param("friendId") Long friendId);

    int insert(UserFriend relation);

    int updateStatus(@Param("id") Long id, @Param("expected") String expected, @Param("status") String status);

    int reopen(@Param("id") Long id, @Param("userId") Long userId, @Param("friendId") Long friendId);

    /** 已通过的好友（双向） */
    List<UserFriend> findAcceptedFriends(@Param("userId") Long userId);

    /** 我收到的待处理申请 */
    List<UserFriend> findPendingRequests(@Param("userId") Long userId);

    /** 删除好友关系（双向） */
    int deleteRelation(@Param("userId") Long userId, @Param("friendId") Long friendId);
}
