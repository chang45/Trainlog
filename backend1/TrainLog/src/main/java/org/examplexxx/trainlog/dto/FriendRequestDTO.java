package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 发送好友申请。
 */
@Data
public class FriendRequestDTO {

    /** 要添加的用户 ID */
    @Schema(description = "对方的用户编号")
    private Long friendId;
}
