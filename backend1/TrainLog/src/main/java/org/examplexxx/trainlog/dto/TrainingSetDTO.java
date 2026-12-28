package org.examplexxx.trainlog.dto;

import lombok.Data;
import java.math.BigDecimal;

/** 单组力量训练数据。组号由服务端按提交顺序生成。 */
@Data
public class TrainingSetDTO {
    private Long recordId;
    private Integer setNumber;
    private Integer reps;
    private BigDecimal weightKg;
    private Integer restSeconds;
}
