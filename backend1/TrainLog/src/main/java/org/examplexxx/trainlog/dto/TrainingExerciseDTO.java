package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 管理员新增/编辑动作。
 */
@Data
public class TrainingExerciseDTO {

    /** 动作名称 */
    @Schema(description = "动作名称")
    private String name;

    /** 目标肌群：CHEST/BACK/LEG/HIPS/SHOULDER/ARM/CORE/CARDIO */
    @Schema(description = "目标肌群，如 CHEST")
    private String muscleGroup;

    /** STRENGTH / CARDIO */
    @Schema(description = "训练分类，STRENGTH 表示力量，CARDIO 表示有氧")
    private String category;

    /** BEGINNER/INTERMEDIATE/ADVANCED */
    @Schema(description = "动作难度")
    private String difficulty;

    /** 器械 */
    @Schema(description = "所需器械")
    private String equipment;

    /** 简介 */
    @Schema(description = "动作说明")
    private String description;

    /** 要点，用；分隔 */
    @Schema(description = "动作要领及注意事项")
    private String tips;

    /** 教学视频地址 */
    @Schema(description = "教学视频地址")
    private String videoUrl;

    /** 封面图 */
    @Schema(description = "视频封面地址")
    private String coverUrl;
}
