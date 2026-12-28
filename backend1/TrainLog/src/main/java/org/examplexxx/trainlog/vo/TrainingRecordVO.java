package org.examplexxx.trainlog.vo;

import lombok.Data;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.examplexxx.trainlog.dto.TrainingSetDTO;

/**
 * 训练记录返回给前端的结构。
 * 注意不要直接把 entity 返回出去（里面有 userId 等内部字段）。
 */
@Data
public class TrainingRecordVO {

    private Long id;
    private Long taskId;
    private Long exerciseId;
    private Long sessionId;
    private List<TrainingSetDTO> setDetails = List.of();
    private String title;
    private String category;
    private String type;
    private LocalDate trainingDate;
    private Integer durationMinutes;
    private BigDecimal distanceKm;
    private Integer sets;
    private Integer reps;
    private BigDecimal weightKg;
    private Integer calories;
    /** 自动估算：PENDING / PROCESSING / READY / FAILED；旧记录可能为空。 */
    private String calorieStatus;
    /** AI / FORMULA / MANUAL */
    private String calorieSource;
    private Integer intensity;
    private String notes;

    public static TrainingRecordVO from(TrainingRecord record) {
        if (record == null) {
            return null;
        }
        TrainingRecordVO vo = new TrainingRecordVO();
        BeanUtils.copyProperties(record, vo);
        return vo;
    }
}
