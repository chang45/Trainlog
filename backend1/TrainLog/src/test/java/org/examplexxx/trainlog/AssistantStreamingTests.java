package org.examplexxx.trainlog;

import com.volcengine.ark.runtime.model.responses.event.StreamEvent;
import com.volcengine.ark.runtime.model.responses.event.outputtext.OutputTextDeltaEvent;
import com.volcengine.ark.runtime.model.responses.event.response.ResponseCompletedEvent;
import com.volcengine.ark.runtime.service.ArkService;
import io.reactivex.Flowable;
import org.examplexxx.trainlog.entity.AssistantMessage;
import org.examplexxx.trainlog.mapper.*;
import org.examplexxx.trainlog.properties.ArkProperties;
import org.examplexxx.trainlog.service.impl.AssistantServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** 模拟方舟流式事件，不访问外部 API 或真实数据库。 */
class AssistantStreamingTests {
    private final ArkService ark = mock(ArkService.class);
    private final AssistantMessageMapper messages = mock(AssistantMessageMapper.class);

    private AssistantServiceImpl service() {
        ArkProperties properties = new ArkProperties();
        properties.setApiKey("test-only");
        AssistantMessage pending = new AssistantMessage();
        pending.setStatus("PENDING");
        when(messages.findById(10L)).thenReturn(pending);
        when(messages.updateContent(eq(10L), anyString(), anyString())).thenReturn(1);
        return new AssistantServiceImpl(ark, properties, messages, mock(AuthMapper.class),
                mock(UserNutritionTargetMapper.class), mock(TrainingRecordMapper.class), mock(DietRecordMapper.class), mock(WorkoutMapper.class),
                Runnable::run, Runnable::run, mock(PlatformTransactionManager.class));
    }

    private OutputTextDeltaEvent delta(String text) {
        OutputTextDeltaEvent event = mock(OutputTextDeltaEvent.class);
        when(event.getDelta()).thenReturn(text);
        return event;
    }

    @Test
    void firstDeltaIsPersistedBeforeCompletion() {
        var service = service();
        var first = delta("训练");
        var second = delta("计划");
        var completed = mock(ResponseCompletedEvent.class);
        when(ark.streamResponse(any())).thenReturn(Flowable.<StreamEvent>just(first, second, completed));
        ReflectionTestUtils.invokeMethod(service, "generate", 1L, "test", List.of(), 10L);
        var order = inOrder(messages);
        order.verify(messages).updateContent(10L, "训练", "PENDING");
        order.verify(messages).updateContent(10L, "训练计划", "DONE");
    }

    @Test
    void interruptedStreamPreservesPartialTextAndMarksFailure() {
        var service = service();
        var first = delta("训练");
        when(ark.streamResponse(any())).thenReturn(Flowable.<StreamEvent>just(first));
        ReflectionTestUtils.invokeMethod(service, "generate", 1L, "test", List.of(), 10L);
        verify(messages).updateContent(eq(10L), startsWith("训练\n\n"), eq("FAILED"));
        verify(messages, never()).updateContent(eq(10L), anyString(), eq("DONE"));
    }
}
