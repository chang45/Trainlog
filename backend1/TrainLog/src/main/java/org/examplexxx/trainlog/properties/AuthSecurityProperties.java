package org.examplexxx.trainlog.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 登录/注册安全相关配置，对应 application.yml 的 app.security.*
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.security")
public class AuthSecurityProperties {

    /** 同一 IP 每分钟最多登录尝试次数 */
    private int loginPerMinute = 10;

    /** 同一账号每分钟最多验证当前密码的次数。 */
    private int passwordChangePerMinute = 5;

    /** 同一 IP 每分钟最多注册次数 */
    private int registerPerMinute = 5;

    /** 同一 IP 每小时最多注册次数 */
    private int registerPerHour = 3;

    /** 连续登录失败多少次后锁定 */
    private int maxFailures = 5;

    /** 失败计数窗口（秒） */
    private int failureWindowSeconds = 600;

    /** 锁定时间（秒） */
    private int lockSeconds = 600;
}
