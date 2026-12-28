package org.examplexxx.trainlog.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;
import org.examplexxx.trainlog.constant.PasswordConstant;

/** 管理员重置密码入参，目标账号只能由路径指定。 */
@Data
@ToString(onlyExplicitlyIncluded = true)
public class AdminPasswordResetDTO {
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "新密码，需包含英文字母和数字", format = "password",
            minLength = PasswordConstant.MIN_LENGTH, maxLength = PasswordConstant.MAX_LENGTH,
            accessMode = Schema.AccessMode.WRITE_ONLY)
    private String newPassword;
}
