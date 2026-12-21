package org.examplexxx.trainlog.mapper;

import org.apache.ibatis.annotations.Param;
import org.examplexxx.trainlog.entity.DietRecognitionTask;
import org.examplexxx.trainlog.vo.RecognitionFailureVO;
import org.examplexxx.trainlog.vo.RecognitionQueueVO;

import java.time.LocalDate;
import java.util.List;

public interface DietRecognitionTaskMapper {
    int insert(DietRecognitionTask task);
    DietRecognitionTask findByTaskId(String taskId);
    String findTaskIdByRequest(@Param("userId") Long userId, @Param("requestId") String requestId);
    int countPendingByUser(@Param("userId") Long userId);
    RecognitionQueueVO queueSnapshot();
    int savePart(@Param("taskId") String taskId, @Param("partNo") int partNo, @Param("source") String source);
    List<String> readParts(String taskId);
    int clearParts(String taskId);

    int adoptLegacy(@Param("taskId") String taskId, @Param("userId") Long userId,
                    @Param("eatenDate") LocalDate eatenDate, @Param("fromDlq") boolean fromDlq);
    List<String> dueTasks(int limit);
    int reserve(@Param("taskId") String taskId, @Param("deliveryId") String deliveryId,
                @Param("seconds") int seconds, @Param("maxAttempts") int maxAttempts);
    int claim(@Param("taskId") String taskId, @Param("deliveryId") String deliveryId, @Param("seconds") int seconds);
    int renewProcessing(@Param("taskId") String taskId, @Param("deliveryId") String deliveryId,
                        @Param("seconds") int seconds);
    DietRecognitionTask lockCurrent(@Param("taskId") String taskId, @Param("deliveryId") String deliveryId);
    int complete(@Param("taskId") String taskId, @Param("deliveryId") String deliveryId, @Param("recordId") Long recordId);
    int fail(@Param("deliveryId") String deliveryId, @Param("expected") String expected,
             @Param("reason") String reason, @Param("maxAttempts") int maxAttempts,
             @Param("delay") int delay, @Param("expiredOnly") boolean expiredOnly);
    List<DietRecognitionTask> expired(int limit);
    int noteDeadLetter(@Param("taskId") String taskId, @Param("deliveryId") String deliveryId);
    List<RecognitionFailureVO> failures(@Param("offset") long offset, @Param("limit") int limit);
    long failureCount();

    /** 管理员：识别成功任务列表 */
    List<RecognitionFailureVO> successes(@Param("offset") long offset, @Param("limit") int limit);
    long successCount();
    int replay(@Param("taskId") String taskId, @Param("manualRetries") int manualRetries);
}
