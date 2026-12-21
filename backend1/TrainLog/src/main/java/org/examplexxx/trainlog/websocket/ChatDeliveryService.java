package org.examplexxx.trainlog.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.vo.ChatMessageVO;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import static org.examplexxx.trainlog.constant.ChatConcurrencyConstant.*;

@Component
@Slf4j
public class ChatDeliveryService {
    static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final StringRedisTemplate redis;
    private final ChatConnectionRegistry connections;
    public ChatDeliveryService(StringRedisTemplate redis, ChatConnectionRegistry connections) {
        this.redis = redis; this.connections = connections;
    }
    @TransactionalEventListener
    public void publish(ChatCommittedEvent event) {
        try {
            Long listeners = redis.convertAndSend(REDIS_DELIVERY_CHANNEL, JSON.writeValueAsString(event.message()));
            if (listeners == null || listeners == 0) deliver(event.message());
        } catch (Exception e) {
            log.warn("Chat realtime delivery unavailable: {}", e.getClass().getSimpleName());
            deliver(event.message());
        }
    }
    public void receive(byte[] body) {
        try { deliver(JSON.readValue(body, ChatMessageVO.class)); }
        catch (Exception e) { log.warn("Chat delivery decode failed: {}", e.getClass().getSimpleName()); }
    }
    private void deliver(ChatMessageVO message) {
        try {
            connections.broadcast(message.getFromUserId(), JSON.writeValueAsString(frame(CHAT, message, true)));
            connections.broadcast(message.getToUserId(), JSON.writeValueAsString(frame(CHAT, message, false)));
        } catch (Exception e) { log.warn("Chat delivery failed: {}", e.getClass().getSimpleName()); }
    }
    static WebSocketMessage frame(String type, ChatMessageVO message, boolean mine) {
        WebSocketMessage out = new WebSocketMessage();
        out.setType(type); out.setId(message.getId()); out.setClientMessageId(message.getClientMessageId());
        out.setFromUserId(message.getFromUserId()); out.setToUserId(message.getToUserId());
        out.setContent(message.getContent()); out.setMessageType(message.getType());
        out.setCreatedAt(message.getCreatedAt()); out.setMine(mine);
        return out;
    }
}
