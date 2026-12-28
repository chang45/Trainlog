package org.examplexxx.trainlog.utils;

import org.examplexxx.trainlog.dto.TrainingRecordDTO;
import org.examplexxx.trainlog.dto.TrainingSetDTO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.enums.TrainingType;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.WorkoutMapper;
import org.examplexxx.trainlog.vo.TrainingRecordVO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class WorkoutRecordUtil {
    private WorkoutRecordUtil() {}

    /** 校验逐组数据并生成旧版统计兼容字段，真正容量仍按每组计算。 */
    public static void normalizeSets(TrainingRecordDTO dto) {
        if (dto == null || dto.getSetDetails() == null || dto.getSetDetails().isEmpty()) return;
        if (!TrainingType.find(dto.getType()).map(t -> "STRENGTH".equals(t.getCategory())).orElse(false))
            throw new BizException(ErrorCode.FIELD_INVALID, "逐组记录");
        if (dto.getSetDetails().size() > 99) throw new BizException(ErrorCode.FIELD_INVALID, "组数");
        int number = 0;
        BigDecimal peak = null;
        for (TrainingSetDTO set : dto.getSetDetails()) {
            if (set == null || set.getReps() == null || set.getReps() < 1 || set.getReps() > 200
                    || (set.getWeightKg() != null && (set.getWeightKg().signum() < 0
                    || set.getWeightKg().compareTo(BigDecimal.valueOf(999)) > 0 || set.getWeightKg().stripTrailingZeros().scale() > 2))
                    || (set.getRestSeconds() != null && (set.getRestSeconds() < 0 || set.getRestSeconds() > 3600)))
                throw new BizException(ErrorCode.FIELD_INVALID, "单组训练数据");
            set.setSetNumber(++number);
            if (set.getRestSeconds() == null) set.setRestSeconds(0);
            if (set.getWeightKg() != null && (peak == null || set.getWeightKg().compareTo(peak) > 0))
                peak = set.getWeightKg();
        }
        dto.setSets(number);
        dto.setReps(dto.getSetDetails().get(0).getReps());
        dto.setWeightKg(peak);
    }

    public static void enrich(WorkoutMapper mapper, List<TrainingRecordVO> records) {
        if (records.isEmpty()) return;
        List<Long> ids = records.stream().map(TrainingRecordVO::getId).toList();
        var details = mapper.details(ids).stream().collect(Collectors.toMap(d -> d.getRecordId(), Function.identity()));
        Map<Long, List<TrainingSetDTO>> sets = mapper.sets(ids).stream()
                .collect(Collectors.groupingBy(TrainingSetDTO::getRecordId));
        for (TrainingRecordVO record : records) {
            var detail = details.get(record.getId());
            if (detail != null) {
                record.setExerciseId(detail.getExerciseId());
                record.setSessionId(detail.getSessionId());
            }
            record.setSetDetails(sets.getOrDefault(record.getId(), List.of()));
        }
    }
}
