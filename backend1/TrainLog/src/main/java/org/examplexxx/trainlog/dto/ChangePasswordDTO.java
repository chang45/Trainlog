package org.examplexxx.trainlog.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;
import org.examplexxx.trainlog.constant.PasswordConstant;

/** 仅接收密码，不在响应或 toString 中返回密码。 */
@Data
@ToString(onlyExplicitlyIncluded = true)
public class ChangePasswordDTO {
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "当前登录密码", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String currentPassword;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "新密码，8 至 64 位且包含英文字母和数字", format = "password",
            minLength = PasswordConstant.MIN_LENGTH, maxLength = PasswordConstant.MAX_LENGTH,
            accessMode = Schema.AccessMode.WRITE_ONLY)
    private String newPassword;
}
