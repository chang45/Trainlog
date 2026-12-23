package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 教练安排一周的训练任务。 */
@Data
public class CoachTaskDTO {
    /** 编辑时为已有周任务或个人计划项的主键，新项目为空。 */
    @Schema(description = "编辑时使用的已有任务或计划项编号")
    private Long id;
    /** 学员自建计划项的阶段目标。 */
    @Schema(description = "训练目标")
    private String goal;
    @Schema(description = "关联计划编号")
    private Long programId;
    @Schema(description = "计划训练日期")
    private LocalDate scheduledDate;
    @Schema(description = "训练分类，STRENGTH 表示力量，CARDIO 表示有氧")
    private String category;
    @Schema(description = "训练项目代码，如 RUNNING")
    private String type;
    @Schema(description = "目标时长，单位分钟")
    private Integer targetDuration;
    @Schema(description = "目标距离，单位公里")
    private BigDecimal targetDistance;
    @Schema(description = "训练备注")
    private String note;
}
