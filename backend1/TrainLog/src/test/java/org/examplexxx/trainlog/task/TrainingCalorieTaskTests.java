package org.examplexxx.trainlog.task;

import org.examplexxx.trainlog.dto.CaloriesDTO;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.mapper.TrainingCalorieMapper;
import org.examplexxx.trainlog.service.CaloriesService;
import org.examplexxx.trainlog.vo.CaloriesVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;

import static org.examplexxx.trainlog.constant.TrainingCalorieConstant.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TrainingCalorieTaskTests {
    private final TrainingCalorieMapper mapper = mock(TrainingCalorieMapper.class);
    private final CaloriesService estimator = mock(CaloriesService.class);
    private final TrainingRecord job = new TrainingRecord();
    private final TrainingCalorieTask task = new TrainingCalorieTask(mapper, estimator, Runnable::run);

    @BeforeEach void setup() {
        job.setId(1L);
        job.setUserId(9L);
        job.setCalorieJobId("job");
        job.setCalorieAttempts(0);
        job.setType("CHEST");
        job.setDurationMinutes(30);
        job.setSets(4);
        job.setReps(8);
        when(mapper.claim(1L, "job", 0, MAX_ATTEMPTS, LEASE_SECONDS)).thenReturn(1);
        when(mapper.claimed(1L, "job", 1)).thenReturn(job);
    }

    @Test void estimatesForPersistedUserAndWritesOnlyClaimedAttempt() {
        when(estimator.estimateForUser(eq(9L), any())).thenReturn(new CaloriesVO(160, "FORMULA", "test"));
        task.process(job);
        ArgumentCaptor<CaloriesDTO> input = ArgumentCaptor.forClass(CaloriesDTO.class);
        verify(estimator).estimateForUser(eq(9L), input.capture());
        assertEquals(30, input.getValue().getDurationMinutes());
        assertEquals(4, input.getValue().getSets());
        verify(mapper).complete(1L, "job", 1, 160, "FORMULA");
    }

    @Test void duplicateDeliveryDoesNotEstimate() {
        when(mapper.claim(1L, "job", 0, MAX_ATTEMPTS, LEASE_SECONDS)).thenReturn(0);
        task.process(job);
        verifyNoInteractions(estimator);
        verify(mapper, never()).complete(anyLong(), anyString(), anyInt(), anyInt(), anyString());
    }

    @Test void failureSchedulesRetryAndNeverWritesCalories() {
        when(estimator.estimateForUser(eq(9L), any())).thenThrow(new IllegalStateException("test failure"));
        task.process(job);
        verify(mapper).fail(1L, "job", 1, MAX_ATTEMPTS, RETRY_SECONDS);
        verify(mapper, never()).complete(anyLong(), anyString(), anyInt(), anyInt(), anyString());
    }

    @Test void fullExecutorLeavesJobInDatabaseUntilNextScan() {
        when(mapper.due(BATCH_SIZE, MAX_ATTEMPTS)).thenReturn(List.of(job));
        new TrainingCalorieTask(mapper, estimator, command -> { throw new RejectedExecutionException(); }).scan();
        verify(mapper, never()).claim(anyLong(), anyString(), anyInt(), anyInt(), anyInt());
        verifyNoInteractions(estimator);
    }

    @Test void ambiguousClaimFailureDoesNotReleaseOtherWorkersLease() {
        when(mapper.claim(1L, "job", 0, MAX_ATTEMPTS, LEASE_SECONDS)).thenThrow(new IllegalStateException());
        task.process(job);
        verify(mapper, never()).fail(anyLong(), anyString(), anyInt(), anyInt(), anyInt());
        verifyNoInteractions(estimator);
    }
}
