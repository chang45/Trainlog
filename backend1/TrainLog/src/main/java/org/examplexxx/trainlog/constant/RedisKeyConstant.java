package org.examplexxx.trainlog.constant;

/**
 * Redis key 前缀常量。
 * 所有 key 都在这里统一管理，避免散落在各个 Service 里。
 */
public final class RedisKeyConstant {

    private RedisKeyConstant() {
    }

    /** 验证码：auth:captcha:{id} */
    public static final String CAPTCHA = "auth:captcha:";

    /** 登录失败次数：auth:login:fail:{username} */
    public static final String LOGIN_FAIL = "auth:login:fail:";

    /** 登录锁定标记：auth:login:block:{username} */
    public static final String LOGIN_BLOCK = "auth:login:block:";

    /** 登录分布式锁：auth:login:lock:{username} */
    public static final String LOGIN_LOCK = "auth:login:lock:";

    /** 登录 IP 维度限流：auth:login:ip:{ip} */
    public static final String LOGIN_IP = "auth:login:ip:";

    /** 登录用户维度限流：auth:login:user:{username} */
    public static final String LOGIN_USER = "auth:login:user:";
    public static final String CHANGE_PASSWORD = "auth:password:change:";

    /** 注册分布式锁：auth:register:lock:{username} */
    public static final String REGISTER_LOCK = "auth:register:lock:";

    /** 注册 IP 每分钟限流：auth:register:ip:min:{ip} */
    public static final String REGISTER_IP_MIN = "auth:register:ip:min:";

    /** 注册 IP 每小时限流：auth:register:ip:hour:{ip} */
    public static final String REGISTER_IP_HOUR = "auth:register:ip:hour:";

    /** 登出后的 token 黑名单：auth:token:blacklist:{tokenHash} */
    public static final String TOKEN_BLACKLIST = "auth:token:blacklist:";

    /** AI 接口限流：ai:rate:{userId} */
    public static final String AI_RATE_LIMIT = "ai:rate:";
    public static final String RECOGNITION_RATE_LIMIT = "diet:recognition:rate:";
}
