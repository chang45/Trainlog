package org.examplexxx.trainlog.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.vo.ChatMessageVO;
import org.examplexxx.trainlog.mapper.AuthMapper;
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
    private final AuthMapper users;
    public ChatDeliveryService(StringRedisTemplate redis, ChatConnectionRegistry connections, AuthMapper users) {
        this.redis = redis; this.connections = connections; this.users = users;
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
            deliverTo(message.getFromUserId(), message, true);
            deliverTo(message.getToUserId(), message, false);
        } catch (Exception e) { log.warn("Chat delivery failed: {}", e.getClass().getSimpleName()); }
    }
    private void deliverTo(Long userId, ChatMessageVO message, boolean mine) throws java.io.IOException {
        if (!connections.hasConnections(userId)) return;
        // 另一个服务实例完成改密时，旧连接也不能继续接收推送。
        var user = users.findById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getEnabled())) return;
        connections.closeOlderSessions(userId, user.getPasswordVersion());
        connections.broadcast(userId, JSON.writeValueAsString(frame(CHAT, message, mine)));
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
