package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.TrainingProgram;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 训练计划数据访问。SQL 在 resources/mapper/TrainingProgramMapper.xml。
 */
public interface TrainingProgramMapper {

    int insert(TrainingProgram program);

    TrainingProgram findById(@Param("id") Long id, @Param("userId") Long userId);

    List<TrainingProgram> findByUser(@Param("userId") Long userId);

    int update(TrainingProgram program);

    int updateActive(@Param("id") Long id,
                     @Param("userId") Long userId,
                     @Param("active") boolean active,
                     @Param("updatedAt") LocalDateTime updatedAt);

    /** 把该用户其它计划都设为非当前 */
    int clearActive(@Param("userId") Long userId);

    int delete(@Param("id") Long id, @Param("userId") Long userId);

    int countByUser(@Param("userId") Long userId);

    int bumpVersion(@Param("id") Long id, @Param("userId") Long userId);
}
