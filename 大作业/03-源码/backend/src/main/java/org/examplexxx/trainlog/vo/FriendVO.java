package org.examplexxx.trainlog.vo;

import lombok.Data;

/**
 * 好友列表项。
 */
@Data
public class FriendVO {

    private Long id;

    private String username;

    private String nickname;

    /** 该好友发给我的未读消息数 */
    private Integer unreadCount;
}
