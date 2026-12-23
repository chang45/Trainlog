package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 计划项入参：练什么。
 */
@Data
public class TrainingProgramItemDTO {

    /** 训练大类：STRENGTH / CARDIO */
    @Schema(description = "训练分类，STRENGTH 表示力量，CARDIO 表示有氧")
    private String category;

    /** 具体项目，留空表示该大类任意 */
    @Schema(description = "训练项目代码，如 RUNNING")
    private String type;

    /** 阶段目标：BULK 增肌 / CUT 减脂 */
    @Schema(description = "训练目标")
    private String goal;

    /** 备注 */
    @Schema(description = "训练备注")
    private String note;

    /** 同一天内的排序，选填 */
    @Schema(description = "项目排序值")
    private Integer sort;
}
