package org.examplexxx.trainlog.dto;

import lombok.Data;

/** 已上传到 OSS 的头像地址。 */
@Data
public class AvatarDTO {
    private String avatarUrl;
    private Integer profileVersion;
}
