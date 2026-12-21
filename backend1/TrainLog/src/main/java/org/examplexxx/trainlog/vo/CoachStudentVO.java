package org.examplexxx.trainlog.vo;

import lombok.Data;
import java.time.LocalDate;

/** 教练工作台学员摘要。 */
@Data
public class CoachStudentVO {
    private Long id;
    private String nickname;
    private String username;
    private String avatarUrl;
    private LocalDate lastTrainingDate;
    private Integer planned;
    private Integer completed;
}
