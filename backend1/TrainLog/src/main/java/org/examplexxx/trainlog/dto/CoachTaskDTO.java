package org.examplexxx.trainlog.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 教练安排一周的训练任务。 */
@Data
public class CoachTaskDTO {
    /** 编辑时为已有周任务或个人计划项的主键，新项目为空。 */
    private Long id;
    /** 学员自建计划项的阶段目标。 */
    private String goal;
    private Long programId;
    private LocalDate scheduledDate;
    private String category;
    private String type;
    private Integer targetDuration;
    private BigDecimal targetDistance;
    private String note;
}
