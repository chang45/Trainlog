package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 设置动作教学视频。
 */
@Data
public class TrainingExerciseVideoDTO {

    /** 本地教学动画路径或视频文件直链，传空表示清除。 */
    @Schema(description = "教学视频地址")
    private String videoUrl;
}
