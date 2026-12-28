package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.TrainingExerciseDTO;
import org.examplexxx.trainlog.vo.TrainingExerciseVO;

import java.util.List;

/**
 * 动作库：查询（用户）+ 管理（管理员）。
 */
public interface TrainingExerciseService {

    List<TrainingExerciseVO> list(String muscleGroup, String category, String keyword);

    TrainingExerciseVO detail(Long id);

    /** 设置教学视频地址，返回更新后的动作 */
    TrainingExerciseVO updateVideoUrl(Long id, String videoUrl);

    // ==================== 管理员 ====================

    List<TrainingExerciseVO> adminList();

    TrainingExerciseVO createExercise(TrainingExerciseDTO dto);

    TrainingExerciseVO updateExercise(Long id, TrainingExerciseDTO dto);

    void deleteExercise(Long id);
}
