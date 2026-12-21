package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 好友关系，对应表 sys_user_friend。
 */
@Data
public class UserFriend {

    private Long id;

    /** 申请人 ID */
    private Long userId;

    /** 被申请人 ID */
    private Long friendId;

    /** PENDING / ACCEPTED / REJECTED */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
