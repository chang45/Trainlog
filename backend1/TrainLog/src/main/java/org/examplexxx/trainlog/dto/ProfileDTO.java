package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 完善个人资料入参：身高、体重、年龄、性别。
 */
@Data
public class ProfileDTO {
    @Schema(description = "当前资料版本号，用于检测并发修改")
    private Integer profileVersion;

    /** 身高（厘米） */
    @Schema(description = "身高，单位厘米")
    private BigDecimal heightCm;

    /** 体重（公斤） */
    @Schema(description = "体重，单位千克")
    private BigDecimal weightKg;

    /** 年龄 */
    @Schema(description = "年龄，单位岁")
    private Integer age;

    /** 性别：MALE / FEMALE */
    @Schema(description = "性别代码")
    private String gender;
}
