package org.examplexxx.trainlog.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 学员与教练的授权关系。 */
@Data
public class CoachRelation {
    private Long id;
    private Long coachId;
    private Long studentId;
    private String status;
    private Boolean dietAccess;
    private Boolean bodyMetricsAccess;
    private LocalDateTime createdAt;
    private LocalDateTime endedAt;
}
