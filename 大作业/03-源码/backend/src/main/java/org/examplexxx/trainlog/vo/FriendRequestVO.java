package org.examplexxx.trainlog.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 好友申请列表项。
 */
@Data
public class FriendRequestVO {

    private Long id;

    /** 申请人 ID */
    private Long userId;

    private String username;

    private String nickname;

    private LocalDateTime createdAt;
}
