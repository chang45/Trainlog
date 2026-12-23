package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDate;
import java.util.List;

/** 学员的教练计划。 */
@Data
public class CoachProgramDTO {
    @Schema(description = "修改前的计划版本号")
    private Integer version;
    @Schema(description = "训练计划名称")
    private String name;
    @Schema(description = "计划说明")
    private String description;
    @Schema(description = "训练目标")
    private String goal;
    /** 计划所属周的星期一，未指定时为本周。 */
    @Schema(description = "周起始日期，格式 yyyy-MM-dd")
    private LocalDate weekStart;
    /** 一次发布的完整训练安排。 */
    @Schema(description = "本周安排的训练任务")
    private List<CoachTaskDTO> tasks;
}
