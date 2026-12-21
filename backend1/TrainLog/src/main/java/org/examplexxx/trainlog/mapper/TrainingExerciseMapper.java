package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.TrainingExercise;

import java.util.List;

/**
 * 动作库数据访问。SQL 在 resources/mapper/TrainingExerciseMapper.xml。
 */
public interface TrainingExerciseMapper {

    List<TrainingExercise> findAll(@Param("muscleGroup") String muscleGroup,
                                   @Param("category") String category,
                                   @Param("keyword") String keyword);

    TrainingExercise findById(@Param("id") Long id);

    /** 更新教学视频地址（null 表示清除） */
    int updateVideoUrl(@Param("id") Long id, @Param("videoUrl") String videoUrl);

    /** 管理员：新增动作 */
    int insert(TrainingExercise exercise);

    /** 管理员：编辑动作 */
    int update(TrainingExercise exercise);

    /** 管理员：删除动作 */
    int deleteById(@Param("id") Long id);
}
