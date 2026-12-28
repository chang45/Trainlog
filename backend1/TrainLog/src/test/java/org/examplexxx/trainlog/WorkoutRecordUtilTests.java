package org.examplexxx.trainlog;

import org.examplexxx.trainlog.dto.TrainingRecordDTO;
import org.examplexxx.trainlog.dto.TrainingSetDTO;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.utils.WorkoutRecordUtil;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class WorkoutRecordUtilTests {
    private TrainingSetDTO set(int reps, int kg) {
        TrainingSetDTO s = new TrainingSetDTO();
        s.setReps(reps); s.setWeightKg(BigDecimal.valueOf(kg));
        return s;
    }
    @Test void normalizesDifferentSetsWithoutLosingWeights() {
        TrainingRecordDTO dto = new TrainingRecordDTO();
        dto.setType("CHEST"); dto.setSetDetails(List.of(set(8,60),set(6,65)));
        WorkoutRecordUtil.normalizeSets(dto);
        assertEquals(2,dto.getSets());
        assertEquals(BigDecimal.valueOf(65),dto.getWeightKg());
        assertEquals(60,dto.getSetDetails().get(0).getWeightKg().intValue());
        assertEquals(2,dto.getSetDetails().get(1).getSetNumber());
    }
    @Test void rejectsInvalidSet() {
        TrainingRecordDTO dto = new TrainingRecordDTO();
        dto.setType("CHEST"); dto.setSetDetails(List.of(set(0,60)));
        assertThrows(BizException.class, () -> WorkoutRecordUtil.normalizeSets(dto));
    }
}
