package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新增 / 修改训练记录的入参。
 * 项目没有引入 spring-boot-starter-validation，字段校验放在 Service 里手动做。
 */
@Data
public class TrainingRecordDTO {
    private Long exerciseId;
    private List<TrainingSetDTO> setDetails;
    /** 可选：本次训练完成的唯一周任务；省略或传 null 时自动匹配任务。 */
    @Schema(description = "本次完成的周任务编号，可选；不传时自动匹配，同日同种训练最多计一次")
    private Long taskId;

    /** 训练项目，例如：卧推、5 公里慢跑 */
    @Schema(description = "训练标题，如杠铃卧推")
    private String title;

    /** 训练大类：STRENGTH / CARDIO */
    @Schema(description = "训练分类，STRENGTH 表示力量，CARDIO 表示有氧")
    private String category;

    /** 具体项目：CHEST/SHOULDER/BACK/LEG/INCLINE/CYCLING/RUNNING */
    @Schema(description = "训练项目代码，如 RUNNING")
    private String type;

    /** 训练日期，格式 yyyy-MM-dd */
    @Schema(description = "训练日期，格式 yyyy-MM-dd")
    private LocalDate trainingDate;

    /** 时长（分钟） */
    @Schema(description = "训练时长，单位分钟")
    private Integer durationMinutes;

    /** 有氧：距离（公里） */
    @Schema(description = "训练距离，单位公里")
    private BigDecimal distanceKm;

    /** 力量：组数 */
    @Schema(description = "训练组数")
    private Integer sets;

    /** 力量：每组次数 */
    @Schema(description = "每组重复次数")
    private Integer reps;

    /** 力量：重量（公斤） */
    @Schema(description = "训练负重，单位千克")
    private BigDecimal weightKg;

    /** 消耗热量（千卡） */
    @Schema(description = "训练消耗热量，单位千卡")
    private Integer calories;

    /** 主观强度 RPE 1-10 */
    @Schema(description = "主观训练强度 RPE，范围 1 到 10")
    private Integer intensity;

    /** 备注 */
    @Schema(description = "训练备注")
    private String notes;
}
