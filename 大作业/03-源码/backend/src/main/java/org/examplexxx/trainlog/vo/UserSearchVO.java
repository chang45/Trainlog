package org.examplexxx.trainlog.vo;

import lombok.Data;

/**
 * 搜索用户结果。
 */
@Data
public class UserSearchVO {

    private Long id;

    private String username;

    private String nickname;

    /** 与当前用户的关系：NONE / PENDING / ACCEPTED */
    private String relation;
}
