package org.examplexxx.trainlog.mq;

import org.examplexxx.trainlog.mapper.DietRecognitionTaskMapper;
import org.junit.jupiter.api.Test;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.examplexxx.trainlog.constant.RecognitionConstant.*;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;

class DietRecognitionLeaseManagerTests {
    @Test
    void renewsOnlyWhileCurrentDeliveryOwnsAnUnexpiredTask() {
        DietRecognitionTaskMapper tasks = mock(DietRecognitionTaskMapper.class);
        ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
        ScheduledFuture<?> future = mock(ScheduledFuture.class);
        ArgumentCaptor<Runnable> heartbeat = ArgumentCaptor.forClass(Runnable.class);
        doReturn(future).when(scheduler).scheduleWithFixedDelay(heartbeat.capture(),
                eq((long) PROCESSING_HEARTBEAT_SECONDS), eq((long) PROCESSING_HEARTBEAT_SECONDS), eq(TimeUnit.SECONDS));
        when(tasks.renewProcessing("task", "delivery", PROCESSING_TIMEOUT_SECONDS)).thenReturn(1, 0);

        var manager = new DietRecognitionLeaseManager(tasks, scheduler);
        assertSame(future, manager.start("task", "delivery"));
        heartbeat.getValue().run();
        heartbeat.getValue().run();
        heartbeat.getValue().run();

        verify(tasks, times(2)).renewProcessing("task", "delivery", PROCESSING_TIMEOUT_SECONDS);
        manager.shutdown();
        verify(scheduler).shutdownNow();
    }

    @Test
    void retriesHeartbeatAfterTransientDatabaseFailure() {
        DietRecognitionTaskMapper tasks = mock(DietRecognitionTaskMapper.class);
        ScheduledExecutorService scheduler = mock(ScheduledExecutorService.class);
        ArgumentCaptor<Runnable> heartbeat = ArgumentCaptor.forClass(Runnable.class);
        doReturn(mock(ScheduledFuture.class)).when(scheduler)
                .scheduleWithFixedDelay(heartbeat.capture(), anyLong(), anyLong(), eq(TimeUnit.SECONDS));
        when(tasks.renewProcessing("task", "delivery", PROCESSING_TIMEOUT_SECONDS))
                .thenThrow(new IllegalStateException()).thenReturn(1);

        var manager = new DietRecognitionLeaseManager(tasks, scheduler);
        manager.start("task", "delivery");
        heartbeat.getValue().run();
        heartbeat.getValue().run();

        verify(tasks, times(2)).renewProcessing("task", "delivery", PROCESSING_TIMEOUT_SECONDS);
        manager.shutdown();
    }
}
