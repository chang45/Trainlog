package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.OperationLog;

import java.time.LocalDateTime;

/**
 * 操作日志数据访问。SQL 在 resources/mapper/OperationLogMapper.xml。
 */
public interface OperationLogMapper {

    int insert(OperationLog log);

    /** 删除指定时间之前的日志 */
    int deleteBefore(@Param("before") LocalDateTime before);
}
