package org.examplexxx.trainlog.dto;

import lombok.Data;
import java.time.LocalDate;
import java.util.List;

@Data
public class WorkoutSessionDTO {
    private String clientId;
    private String title;
    private LocalDate trainingDate;
    private List<TrainingRecordDTO> records;
}
