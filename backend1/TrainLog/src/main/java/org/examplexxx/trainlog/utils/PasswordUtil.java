package org.examplexxx.trainlog.utils;

import org.examplexxx.trainlog.constant.PasswordConstant;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;

/** 自助修改和管理员重置使用相同的新密码规则。 */
public final class PasswordUtil {
    private PasswordUtil() {}

    /** 校验新密码，保留用户输入的首尾空格。 */
    public static void validateNewPassword(String password) {
        if (password == null || password.length() < PasswordConstant.MIN_LENGTH
                || password.length() > PasswordConstant.MAX_LENGTH
                || !PasswordConstant.REQUIRED_CHARACTERS.matcher(password).matches()) {
            throw new BizException(ErrorCode.NEW_PASSWORD_INVALID);
        }
    }
}
