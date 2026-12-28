package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.dto.TrainingRecordQueryDTO;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.vo.TrainingStatsVO;

import java.time.LocalDate;
import java.util.List;

/**
 * 训练记录数据访问。SQL 全部在 resources/mapper/TrainingRecordMapper.xml。
 */
public interface TrainingRecordMapper {

    int insert(TrainingRecord record);

    TrainingRecord findById(@Param("id") Long id, @Param("userId") Long userId);

    int update(TrainingRecord record);

    int delete(@Param("id") Long id, @Param("userId") Long userId);

    /** 分页查询 */
    List<TrainingRecord> findPage(@Param("userId") Long userId, @Param("q") TrainingRecordQueryDTO query);

    /** 分页总数 */
    long countPage(@Param("userId") Long userId, @Param("q") TrainingRecordQueryDTO query);

    /** 时间段汇总 */
    TrainingStatsVO totals(@Param("userId") Long userId,
                           @Param("from") LocalDate from,
                           @Param("to") LocalDate to);

    /** 每日训练量 */
    List<TrainingStatsVO.DailyStat> daily(@Param("userId") Long userId,
                                          @Param("from") LocalDate from,
                                          @Param("to") LocalDate to);

    /** 按类型分布 */
    List<TrainingStatsVO.TypeStat> byType(@Param("userId") Long userId,
                                          @Param("from") LocalDate from,
                                          @Param("to") LocalDate to);

    /** 最近的训练日期（降序），用于算连续打卡 */
    List<LocalDate> recentDates(@Param("userId") Long userId);

    /** 导出用：查时间段内全部记录（不分页） */
    List<TrainingRecord> findAll(@Param("userId") Long userId,
                                 @Param("from") LocalDate from,
                                 @Param("to") LocalDate to);
}
