package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 热量估算入参：一次训练的信息。
 * 用户身高体重由后端从当前登录用户读，不需要前端传。
 */
@Data
public class CaloriesDTO {

    /** 具体项目：CHEST / SHOULDER / BACK / LEG / INCLINE / CYCLING / RUNNING */
    @Schema(description = "训练项目代码，如 RUNNING")
    private String type;

    /** 时长（分钟） */
    @Schema(description = "训练时长，单位分钟")
    private Integer durationMinutes;

    /** 距离（公里，有氧用） */
    @Schema(description = "训练距离，单位公里")
    private BigDecimal distanceKm;

    /** 组数（力量用） */
    @Schema(description = "训练组数")
    private Integer sets;

    /** 每组次数（力量用） */
    @Schema(description = "每组重复次数")
    private Integer reps;

    /** 负重（公斤，力量用，自重动作可不填） */
    @Schema(description = "训练负重，单位千克")
    private BigDecimal weightKg;

    /** 主观强度 RPE 1-10 */
    @Schema(description = "主观训练强度 RPE，范围 1 到 10")
    private Integer intensity;
}
