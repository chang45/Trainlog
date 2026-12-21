package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.DietRecord;

import java.time.LocalDate;
import java.util.List;

/**
 * 饮食记录数据访问。SQL 在 resources/mapper/DietRecordMapper.xml。
 */
public interface DietRecordMapper {

    int insert(DietRecord record);

    List<DietRecord> findByUserAndDate(@Param("userId") Long userId,
                                       @Param("date") LocalDate date);

    DietRecord findById(@Param("id") Long id, @Param("userId") Long userId);

    int update(DietRecord record);

    int delete(@Param("id") Long id, @Param("userId") Long userId);
}
