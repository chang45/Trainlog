package org.examplexxx.trainlog.vo;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class WorkoutInsightsVO {
    private WorkoutInsightsVO() {}

    @Data
    public static class PersonalRecord {
        private Long exerciseId;
        private String title;
        private BigDecimal maxWeight;
        private BigDecimal maxVolume;
        private BigDecimal totalVolume;
        private Integer recordCount;
        private LocalDate lastDate;
    }

    @Data
    public static class CalendarDay {
        private LocalDate trainingDate;
        private String type;
        private int recordCount;
        private int minutes;
    }

    @Data
    public static class ExerciseTrendPoint {
        private LocalDate trainingDate;
        private BigDecimal maxWeight;
        private BigDecimal volume;
        private Long reps;
        private Long sets;
        private Long recordCount;
    }

    @Data
    public static class RecordDetail {
        private Long recordId;
        private Long sessionId;
        private Long exerciseId;
    }

    @Data
    public static class Notification {
        private Long id;
        private String kind;
        private String title;
        private String body;
        private String linkPath;
        private java.time.LocalDateTime createdAt;
        private java.time.LocalDateTime readAt;
    }
}
