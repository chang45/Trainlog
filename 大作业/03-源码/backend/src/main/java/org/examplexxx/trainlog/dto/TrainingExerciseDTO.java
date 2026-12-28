package org.examplexxx.trainlog.dto;

import lombok.Data;

/**
 * 管理员新增/编辑动作。
 */
@Data
public class TrainingExerciseDTO {

    /** 动作名称 */
    private String name;

    /** 目标肌群：CHEST/BACK/LEG/SHOULDER/ARM/CORE/CARDIO */
    private String muscleGroup;

    /** STRENGTH / CARDIO */
    private String category;

    /** BEGINNER/INTERMEDIATE/ADVANCED */
    private String difficulty;

    /** 器械 */
    private String equipment;

    /** 简介 */
    private String description;

    /** 要点，用；分隔 */
    private String tips;

    /** 教学视频地址 */
    private String videoUrl;

    /** 封面图 */
    private String coverUrl;
}
