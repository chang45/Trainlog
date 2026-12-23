package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 登录入参。
 * 项目没有引入 spring-boot-starter-validation，所以这里不加校验注解，
 * 参数合法性由 AuthServiceImpl 手动判断。
 */
@Data
public class LoginDTO {

    /** 用户名 */
    @Schema(description = "账号用户名")
    private String username;

    /** 密码（明文，交给服务端 Argon2 校验） */
    @Schema(description = "账号密码")
    private String password;

    /** 昵称（仅注册使用，选填，不填则用用户名） */
    @Schema(description = "注册时可选填的显示昵称")
    private String nickname;

    /** 验证码唯一标识，前端从 /api/captcha 返回的 id 里拿 */
    @Schema(description = "获取验证码接口返回的 id")
    private String captchaId;

    /** 用户输入的图片验证码 */
    @Schema(description = "图片中显示的验证码")
    private String captchaCode;
}
