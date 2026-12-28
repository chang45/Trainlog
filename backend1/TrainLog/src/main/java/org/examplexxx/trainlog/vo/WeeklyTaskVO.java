package org.examplexxx.trainlog.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 周任务与单次完成情况。 */
@Data
public class WeeklyTaskVO {
    private Long id;
    private Long studentId;
    private Long programId;
    private Long programItemId;
    private Long coachRelationId;
    private Long createdBy;
    private String programName;
    private String category;
    private String type;
    private String note;
    private LocalDate weekStart;
    private LocalDate scheduledDate;
    private Integer targetDuration;
    private BigDecimal targetDistance;
    private Long recordId;
    private LocalDate trainingDate;
    private Integer actualDuration;
    private Integer recordCount;
    private Integer actualCalories;
    private BigDecimal actualDistance;
    private String status;
}
