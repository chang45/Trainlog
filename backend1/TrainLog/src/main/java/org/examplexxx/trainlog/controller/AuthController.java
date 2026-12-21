package org.examplexxx.trainlog.controller;

import org.examplexxx.trainlog.constant.AuthMessageConstant;
import org.examplexxx.trainlog.dto.LoginDTO;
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
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody LoginDTO dto) {
        return Result.success(AuthMessageConstant.LOGIN_SUCCESS, authService.login(dto));
    }

    /**
     * 注册：POST /auth/register，注册成功直接返回 token，前端存起来就是已登录状态
     */
    @PostMapping("/register")
    public Result<LoginVO> register(@RequestBody LoginDTO dto) {
        return Result.success(AuthMessageConstant.REGISTER_SUCCESS, authService.register(dto));
    }

    /**
     * 当前登录用户信息（含身高体重）
     */
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.success(authService.getCurrentUser());
    }

    /**
     * 保存身高体重
     */
    @PutMapping("/profile")
    public Result<UserVO> updateProfile(@RequestBody ProfileDTO dto) {
        return Result.success(AuthMessageConstant.PROFILE_SAVED, authService.updateProfile(dto));
    }

    /** 保存当前用户上传到 OSS 的头像。 */
    @PutMapping("/avatar")
    public Result<UserVO> updateAvatar(@RequestBody AvatarDTO dto) {
        return Result.success(authService.updateAvatar(dto));
    }

    /**
     * 退出登录：POST /auth/logout
     *
     * <p>把当前 token 加入 Redis 黑名单，直到它自然过期。
     */
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.<Void>success(AuthMessageConstant.LOGOUT_SUCCESS, null);
    }
}
