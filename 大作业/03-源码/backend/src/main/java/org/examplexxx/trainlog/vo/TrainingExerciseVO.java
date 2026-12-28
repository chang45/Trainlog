package org.examplexxx.trainlog.vo;

import lombok.Getter;
import lombok.Setter;
import org.examplexxx.trainlog.entity.TrainingExercise;
import org.springframework.beans.BeanUtils;

/** 编辑时使用原始地址，签名地址仅供展示，不写回数据库。 */
@Getter
@Setter
public class TrainingExerciseVO extends TrainingExercise {
    private String playbackUrl;
    private String posterUrl;
    private String anglesPlaybackUrl;
    private String anglesPosterUrl;
    private Long mediaExpiresAt;

    public TrainingExerciseVO(TrainingExercise exercise) {
        BeanUtils.copyProperties(exercise, this);
    }
}
