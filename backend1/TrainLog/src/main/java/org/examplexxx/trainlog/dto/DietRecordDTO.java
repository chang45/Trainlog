package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新增饮食记录入参。
 */
@Data
public class DietRecordDTO {

    /** BREAKFAST / LUNCH / DINNER */
    @Schema(description = "餐次，如 BREAKFAST、LUNCH、DINNER")
    private String mealType;

    @Schema(description = "食物名称")
    private String foodName;

    @Schema(description = "摄入热量，单位千卡")
    private Integer calories;

    @Schema(description = "蛋白质，单位克")
    private BigDecimal protein;

    @Schema(description = "碳水化合物，单位克")
    private BigDecimal carbs;

    @Schema(description = "脂肪，单位克")
    private BigDecimal fat;

    @Schema(description = "用餐日期，格式 yyyy-MM-dd")
    private LocalDate eatenDate;
}
