package org.examplexxx.trainlog.vo;

import lombok.Data;
import java.time.LocalDate;
import java.util.List;

@Data
public class WorkoutSessionVO {
    private Long id;
    private String title;
    private LocalDate trainingDate;
    private int recordCount;
    private int totalMinutes;
    private List<TrainingRecordVO> records;
}
