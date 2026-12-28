package org.examplexxx.trainlog.dto;

import lombok.Data;

/**
 * 设置动作教学视频。
 */
@Data
public class TrainingExerciseVideoDTO {

    /** 本地教学动画路径或视频文件直链，传空表示清除。 */
    private String videoUrl;
}
