package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 每日自动消耗热量推算入参。
 * 不传的字段用当前登录用户资料里的值。
 */
@Data
public class DailyCaloriesDTO {

    @Schema(description = "身高，单位厘米")
    private BigDecimal heightCm;

    @Schema(description = "体重，单位千克")
    private BigDecimal weightKg;

    @Schema(description = "年龄，单位岁")
    private Integer age;

    /** MALE / FEMALE */
    @Schema(description = "性别代码")
    private String gender;
}
