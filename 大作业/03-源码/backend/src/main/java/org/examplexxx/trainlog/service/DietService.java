package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.DietRecordDTO;
import org.examplexxx.trainlog.vo.DietRecordVO;

import java.time.LocalDate;
import java.util.List;

public interface DietService {

    List<DietRecordVO> list(LocalDate date);

    DietRecordVO create(DietRecordDTO dto);

    /** 异步识别任务使用数据库内的用户和任务编号。 */
    DietRecordVO createForUser(Long userId, DietRecordDTO dto, String recognitionTaskId);

    DietRecordVO update(Long id, DietRecordDTO dto);

    void delete(Long id);
}
