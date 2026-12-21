package org.examplexxx.trainlog.config;

import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageProperties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class RabbitMqConverterTests {
    @Test
    void recognitionMessageSurvivesJsonRoundTrip() {
        var converter = new RabbitMqConfig().rabbitMessageConverter();
        var original = new DietRecognitionMessageDTO();
        original.setTaskId("task");
        original.setDeliveryId("delivery");
        original.setImageUrl("https://example.invalid/meal.jpg");
        original.setEatenDate("2026-12-16");

        var received = assertInstanceOf(DietRecognitionMessageDTO.class,
                converter.fromMessage(converter.toMessage(original, new MessageProperties())));
        assertEquals(original.getTaskId(), received.getTaskId());
        assertEquals(original.getDeliveryId(), received.getDeliveryId());
        assertEquals(original.getImageUrl(), received.getImageUrl());
        assertEquals(original.getEatenDate(), received.getEatenDate());
    }
}
