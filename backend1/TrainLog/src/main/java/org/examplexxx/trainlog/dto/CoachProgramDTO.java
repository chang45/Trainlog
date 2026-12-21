package org.examplexxx.trainlog.dto;

import lombok.Data;
import java.time.LocalDate;
import java.util.List;

/** 学员的教练计划。 */
@Data
public class CoachProgramDTO {
    private Integer version;
    private String name;
    private String description;
    private String goal;
    /** 计划所属周的星期一，未指定时为本周。 */
    private LocalDate weekStart;
    /** 一次发布的完整训练安排。 */
    private List<CoachTaskDTO> tasks;
}
