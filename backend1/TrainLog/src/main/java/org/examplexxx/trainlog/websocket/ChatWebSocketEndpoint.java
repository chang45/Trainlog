package org.examplexxx.trainlog.websocket;

import io.jsonwebtoken.Claims;
import jakarta.websocket.*;
import jakarta.websocket.server.ServerEndpoint;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.constant.JwtClaimsConstant;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.dto.ChatSendDTO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.properties.JwtProperties;
import org.examplexxx.trainlog.service.ChatService;
import org.examplexxx.trainlog.utils.JwtUtil;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import java.nio.charset.StandardCharsets;
import static org.examplexxx.trainlog.constant.ChatConcurrencyConstant.*;

@ServerEndpoint("/ws/chat")
@Component
@Slf4j
public class ChatWebSocketEndpoint {
    private final ChatService service;
    private final JwtProperties jwt;
    private final ChatConnectionRegistry connections;
    private final StringRedisTemplate redis;
    private final AuthMapper users;
    public ChatWebSocketEndpoint(ChatService service, JwtProperties jwt, ChatConnectionRegistry connections,
                                 StringRedisTemplate redis, AuthMapper users) {
        this.service = service; this.jwt = jwt; this.connections = connections; this.redis = redis; this.users = users;
    }
    @OnOpen
    public void onOpen(Session session) {
        try {
            String token = session.getRequestParameterMap().get("token").get(0);
            Claims claims = JwtUtil.parseJWT(jwt.getAdminSecretKey(), token);
            Long user = Long.valueOf(claims.get(JwtClaimsConstant.USER_ID).toString());
            session.getUserProperties().put("userId", user);
            session.getUserProperties().put(JwtClaimsConstant.PASSWORD_VERSION, JwtUtil.passwordVersion(claims));
            session.getUserProperties().put("expiresAt", claims.getExpiration().getTime());
            session.getUserProperties().put("tokenHash", DigestUtils.md5DigestAsHex(token.getBytes(StandardCharsets.UTF_8)));
            if (!valid(session)) {
                closeInvalid(session); return;
            }
            session.setMaxTextMessageBufferSize(MAX_FRAME_SIZE);
            if (!connections.register(user, session)) {
                connections.close(user, session, CloseReason.CloseCodes.TRY_AGAIN_LATER, "Connection limit");
            } else if (!valid(session)) {
                // 处理鉴权和登记连接之间恰好完成改密的情况。
                closeInvalid(session);
            }
        } catch (Exception e) { closeInvalid(session); }
    }
    @OnMessage
    public void onMessage(String text, Session session) {
        Long user = user(session);
        String requestId = null;
        try {
            if (user == null || !valid(session)) { closeInvalid(session); return; }
            WebSocketMessage in = ChatDeliveryService.JSON.readValue(text, WebSocketMessage.class);
            requestId = in.getClientMessageId();
            if (!CHAT.equals(in.getType())) throw new BizException(ErrorCode.CHAT_FORMAT_INVALID);
            ChatSendDTO dto = new ChatSendDTO();
            dto.setToUserId(in.getToUserId()); dto.setContent(in.getContent());
            dto.setType(in.getMessageType()); dto.setClientMessageId(requestId);
            send(session, ChatDeliveryService.frame(ACK, service.sendFrom(user, dto), true));
        } catch (BizException e) { error(session, requestId, e.getMessage(), e.getCode()); }
        catch (Exception e) {
            log.warn("Chat request failed: {}", e.getClass().getSimpleName());
            error(session, requestId, ErrorCode.CONCURRENCY_UNAVAILABLE.getMessage(), 503);
        }
    }
    @OnClose public void onClose(Session session) { connections.remove(user(session), session); }
    @OnError public void onError(Session session, Throwable e) {
        if (session != null) connections.close(user(session), session, CloseReason.CloseCodes.UNEXPECTED_CONDITION, "Reconnect");
    }
    private Long user(Session session) { return (Long) session.getUserProperties().get("userId"); }
    private boolean valid(Session session) {
        SysUser account = users.findById(user(session));
        return account != null && Integer.valueOf(1).equals(account.getEnabled())
                && Integer.valueOf(account.getPasswordVersion()).equals(session.getUserProperties().get(JwtClaimsConstant.PASSWORD_VERSION))
                && (Long) session.getUserProperties().get("expiresAt") > System.currentTimeMillis()
                && !Boolean.TRUE.equals(redis.hasKey(RedisKeyConstant.TOKEN_BLACKLIST + session.getUserProperties().get("tokenHash")));
    }
    private void closeInvalid(Session session) {
        connections.close(user(session), session, CloseReason.CloseCodes.VIOLATED_POLICY, "Authentication expired");
    }
    private void error(Session session, String requestId, String message, int code) {
        WebSocketMessage frame = new WebSocketMessage();
        frame.setType(ERROR); frame.setClientMessageId(requestId); frame.setMessage(message); frame.setCode(code);
        send(session, frame);
    }
    private void send(Session session, WebSocketMessage frame) {
        try { if (user(session) != null) connections.send(user(session), session, ChatDeliveryService.JSON.writeValueAsString(frame)); }
        catch (Exception e) { log.warn("Chat response failed: {}", e.getClass().getSimpleName()); }
    }
}
