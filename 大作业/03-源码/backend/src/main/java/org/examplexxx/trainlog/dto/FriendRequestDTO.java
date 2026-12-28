package org.examplexxx.trainlog.dto;

import lombok.Data;

/**
 * 发送好友申请。
 */
@Data
public class FriendRequestDTO {

    /** 要添加的用户 ID */
    private Long friendId;
}
