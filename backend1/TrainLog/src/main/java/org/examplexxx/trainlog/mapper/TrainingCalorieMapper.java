package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.TrainingRecord;
import java.util.List;

public interface TrainingCalorieMapper {
    List<TrainingRecord> due(@Param("limit") int limit, @Param("maxAttempts") int maxAttempts);

    int claim(@Param("id") Long id, @Param("jobId") String jobId, @Param("attempts") int attempts,
              @Param("maxAttempts") int maxAttempts, @Param("leaseSeconds") int leaseSeconds);

    TrainingRecord claimed(@Param("id") Long id, @Param("jobId") String jobId, @Param("attempt") int attempt);

    int complete(@Param("id") Long id, @Param("jobId") String jobId, @Param("attempt") int attempt,
                 @Param("calories") int calories, @Param("source") String source);

    int fail(@Param("id") Long id, @Param("jobId") String jobId, @Param("attempt") int attempt,
             @Param("maxAttempts") int maxAttempts, @Param("delaySeconds") int delaySeconds);

    int failExpired(@Param("maxAttempts") int maxAttempts);
}
