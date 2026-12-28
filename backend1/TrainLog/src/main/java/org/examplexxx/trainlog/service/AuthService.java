package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.LoginDTO;
import org.examplexxx.trainlog.dto.ChangePasswordDTO;
import org.examplexxx.trainlog.dto.AvatarDTO;
import org.examplexxx.trainlog.dto.ProfileDTO;
import org.examplexxx.trainlog.vo.LoginVO;
import org.examplexxx.trainlog.vo.UserVO;

public interface AuthService {

    /**
     * 账号密码登录，成功返回 jwt 和用户信息。
     */
    LoginVO login(LoginDTO dto);

    /**
     * 注册，成功直接返回 jwt（注册即登录）。
     */
    LoginVO register(LoginDTO dto);

    /**
     * 当前登录用户信息（含身高体重）。
     */
    UserVO getCurrentUser();

    /**
     * 验证当前密码并使该账号的旧登录凭据失效。
     *
     * @param dto 当前密码与符合长度和字符要求的新密码
     * @throws org.examplexxx.trainlog.exception.BizException 登录失效、密码校验失败或触发限流时抛出
     */
    void changePassword(ChangePasswordDTO dto);

    /**
     * 保存身高体重。
     */
    UserVO updateProfile(ProfileDTO dto);

    UserVO updateAvatar(AvatarDTO dto);

    /** 退出登录：把当前 token 加入 Redis 黑名单，直到它自然过期 */
    void logout();
}
