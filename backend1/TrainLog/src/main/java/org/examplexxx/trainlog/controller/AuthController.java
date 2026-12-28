package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.AuthMessageConstant;
import org.examplexxx.trainlog.dto.LoginDTO;
import org.examplexxx.trainlog.dto.ChangePasswordDTO;
import org.examplexxx.trainlog.dto.AvatarDTO;
import org.examplexxx.trainlog.dto.ProfileDTO;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.AuthService;
import org.examplexxx.trainlog.vo.LoginVO;
import org.examplexxx.trainlog.vo.UserVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "登录注册与个人资料")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 登录：POST /auth/login
     */
    @Operation(summary = "用户登录", description = "先获取图形验证码，再提交用户名、密码和验证码。登录成功后返回访问令牌。")
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody LoginDTO dto) {
        return Result.success(AuthMessageConstant.LOGIN_SUCCESS, authService.login(dto));
    }

    /**
     * 注册：POST /auth/register，注册成功直接返回 token，前端存起来就是已登录状态
     */
    @Operation(summary = "注册账号并登录", description = "提交账号、密码、图形验证码及可选昵称，注册成功后直接返回访问令牌。")
    @PostMapping("/register")
    public Result<LoginVO> register(@RequestBody LoginDTO dto) {
        return Result.success(AuthMessageConstant.REGISTER_SUCCESS, authService.register(dto));
    }

    /**
     * 当前登录用户信息（含身高体重）
     */
    @Operation(summary = "获取当前登录用户", description = "读取当前账号的身份、角色和个人资料，用于恢复登录状态。")
    @SecurityRequirement(name = "loginToken")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.getCurrentUser());
    }

    /**
     * 修改当前登录账号的密码。
     *
     * @param dto 当前密码与新密码，账号由登录态确定
     * @return 修改成功及重新登录提示
     * @throws org.examplexxx.trainlog.exception.BizException 登录失效、密码校验失败或触发限流时抛出
     */
    @Operation(summary = "修改当前账号密码", description = "验证当前密码后设置新密码。成功后该账号所有设备需重新登录。")
    @SecurityRequirement(name = "loginToken")
    @PutMapping("/password")
    public Result<Void> changePassword(@RequestBody ChangePasswordDTO dto) {
        authService.changePassword(dto);
        return Result.success(AuthMessageConstant.PASSWORD_CHANGED, null);
    }

    /**
     * 保存身高体重
     */
    @Operation(summary = "修改个人资料", description = "更新身高、体重、年龄和性别。使用最新资料版本提交，避免覆盖其他设备的修改。")
    @SecurityRequirement(name = "loginToken")
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@RequestBody ProfileDTO dto) {
        return Result.success(AuthMessageConstant.PROFILE_SAVED, authService.updateProfile(dto));
    }

    /** 保存当前用户上传到 OSS 的头像。 */
    @Operation(summary = "更新个人头像", description = "先上传图片，再提交返回的头像地址和当前资料版本。")
    @SecurityRequirement(name = "loginToken")
    @PutMapping("/avatar")
    public Result<UserVO> updateAvatar(@RequestBody AvatarDTO dto) {
        return Result.success(authService.updateAvatar(dto));
    }

    /**
     * 退出登录：POST /auth/logout
     *
     * <p>把当前 token 加入 Redis 黑名单，直到它自然过期。
     */
    @Operation(summary = "退出当前登录", description = "将当前访问令牌加入黑名单，直到令牌过期。")
    @SecurityRequirement(name = "loginToken")
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.<Void>success(AuthMessageConstant.LOGOUT_SUCCESS, null);
    }
}
