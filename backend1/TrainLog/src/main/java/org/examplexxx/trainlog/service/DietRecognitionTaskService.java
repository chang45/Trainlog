package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.examplexxx.trainlog.entity.DietRecognitionTask;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.result.PageResult;
import org.examplexxx.trainlog.vo.DietRecognitionTaskVO;
import org.examplexxx.trainlog.vo.DietRecognitionVO;
import org.examplexxx.trainlog.vo.RecognitionFailureVO;
import org.examplexxx.trainlog.vo.RecognitionQueueVO;

public interface DietRecognitionTaskService {
    DietRecognitionTaskVO get(String taskId);
    String enqueue(DietRecognitionTask task, String source);
    void complete(String taskId, String deliveryId, DietRecognitionVO result);
    boolean fail(String deliveryId, String expectedStatus, ErrorCode reason, boolean expiredOnly);
    void adoptLegacy(DietRecognitionMessageDTO message, boolean fromDlq);
    PageResult<RecognitionFailureVO> failures(int page);
    RecognitionQueueVO queueOverview();

    /** 管理员：识别成功任务列表 */
    PageResult<RecognitionFailureVO> successes(int page);
    void replay(String taskId, int manualRetries);
}
