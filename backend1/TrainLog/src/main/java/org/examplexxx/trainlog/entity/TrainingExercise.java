package org.examplexxx.trainlog.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 健身动作库，对应表 training_exercise。
 */
@Data
public class TrainingExercise {

    private Long id;

    /** 动作名称 */
    private String name;

    /** 目标肌群：CHEST/BACK/LEG/HIPS/SHOULDER/ARM/CORE/CARDIO */
    private String muscleGroup;

    /** STRENGTH-力量 / CARDIO-有氧 */
    private String category;

    /** BEGINNER/INTERMEDIATE/ADVANCED */
    private String difficulty;

    /** 所需器械 */
    private String equipment;

    /** 动作简介 */
    private String description;

    /** 要点，用；分隔 */
    private String tips;

    /** 教学视频地址 */
    private String videoUrl;

    /** 封面图 */
    private String coverUrl;

    private Integer sortOrder;

    private LocalDateTime createdAt;
}
