package org.examplexxx.trainlog.entity;

import lombok.Data;
import java.time.LocalDateTime;

/** 教练邀请。 */
@Data
public class CoachInvitation {
    private Long id;
    private Long coachId;
    private Long studentId;
    private String coachName;
    private String status;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
