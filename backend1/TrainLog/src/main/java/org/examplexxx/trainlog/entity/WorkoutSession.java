package org.examplexxx.trainlog.entity;

import lombok.Data;
import java.time.LocalDate;

@Data
public class WorkoutSession {
    private Long id;
    private Long userId;
    private String clientId;
    private String requestHash;
    private String title;
    private LocalDate trainingDate;
}
