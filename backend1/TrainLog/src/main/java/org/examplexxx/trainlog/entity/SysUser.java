package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体，对应数据库表 sys_user
 */
@Data
public class SysUser {

    /** 主键 */
    private Long id;

    /** 登录名（唯一） */
    private String username;

    /** 密码（Argon2id 密文，对应数据库字段 password_hash） */
    private String passwordHash;

    /** 改密时单独递增，已有登录凭证随之失效。 */
    private int passwordVersion;

    /** 昵称 */
    private String nickname;
    /** 头像 OSS 地址 */
    private String avatarUrl;

    /** 角色：USER / ADMIN */
    private String role;

    /** 年龄 */
    private Integer age;

    /** 性别：MALE / FEMALE */
    private String gender;

    /** 是否启用：1-启用，0-禁用 */
    private Integer enabled;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 最后登录时间 */
    private LocalDateTime lastLoginAt;

    /** 累计登录次数 */
    private Integer loginCount;
    /** 个人资料及头像修改版本。 */
    private Integer profileVersion;
}
