package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.TrainingProgramItem;

import java.util.List;

/**
 * 训练计划项数据访问。SQL 在 resources/mapper/TrainingProgramItemMapper.xml。
 */
public interface TrainingProgramItemMapper {

    int insert(TrainingProgramItem item);

    List<TrainingProgramItem> findByProgram(@Param("programId") Long programId);
    List<TrainingProgramItem> findByProgramForUpdate(@Param("programId") Long programId);
    int replaceForCoach(TrainingProgramItem item);

    TrainingProgramItem findById(@Param("id") Long id, @Param("programId") Long programId);

    int update(TrainingProgramItem item);

    int delete(@Param("id") Long id, @Param("programId") Long programId);
}
