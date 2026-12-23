package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 已上传到 OSS 的头像地址。 */
@Data
public class AvatarDTO {
    @Schema(description = "上传到 OSS 后返回的头像地址")
    private String avatarUrl;
    @Schema(description = "当前资料版本号，用于检测并发修改")
    private Integer profileVersion;
}
