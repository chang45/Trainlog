package org.examplexxx.trainlog.config;

import org.examplexxx.trainlog.websocket.ChatDeliveryService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import static org.examplexxx.trainlog.constant.ChatConcurrencyConstant.REDIS_DELIVERY_CHANNEL;

@Configuration
public class ChatDeliveryConfig {
    @Bean
    public RedisMessageListenerContainer chatDeliveryListener(RedisConnectionFactory factory, ChatDeliveryService delivery) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener((message, pattern) -> delivery.receive(message.getBody()), new ChannelTopic(REDIS_DELIVERY_CHANNEL));
        return container;
    }
}
