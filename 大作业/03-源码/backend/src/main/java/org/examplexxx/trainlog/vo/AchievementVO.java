package org.examplexxx.trainlog.vo;

import lombok.Data;

/**
 * 成就徽章。
 */
@Data
public class AchievementVO {

    /** 成就编码 */
    private String code;

    /** 名称 */
    private String title;

    /** 描述 */
    private String description;

    /** 是否已解锁 */
    private boolean unlocked;

    /** 当前进度 */
    private int progress;

    /** 目标值 */
    private int target;
}
