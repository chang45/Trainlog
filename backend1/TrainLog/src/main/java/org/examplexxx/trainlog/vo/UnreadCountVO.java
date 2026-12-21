package org.examplexxx.trainlog.vo;

import lombok.Data;

/**
 * 按好友分组的未读消息数。
 */
@Data
public class UnreadCountVO {

    /** 好友（发送者）ID */
    private Long friendId;

    /** 未读条数 */
    private Integer unreadCount;
}
