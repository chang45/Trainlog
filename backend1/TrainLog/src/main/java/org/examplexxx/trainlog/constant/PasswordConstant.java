package org.examplexxx.trainlog.constant;

import java.time.Duration;
import java.util.regex.Pattern;

/** 修改密码的校验边界与限流窗口。 */
public final class PasswordConstant {
    private PasswordConstant() {}

    /** 新密码最短长度。 */
    public static final int MIN_LENGTH = 8;
    /** 新密码最长长度。 */
    public static final int MAX_LENGTH = 64;
    /** 新密码需同时包含英文字母和数字，保留首尾空格。 */
    public static final Pattern REQUIRED_CHARACTERS = Pattern.compile("(?=.*[A-Za-z])(?=.*[0-9]).+");
    /** 同一账号的改密限流窗口。 */
    public static final Duration CHANGE_WINDOW = Duration.ofMinutes(1);
}
