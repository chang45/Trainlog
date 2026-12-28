package org.examplexxx.trainlog.websocket;

import jakarta.websocket.Session;
import jakarta.websocket.CloseReason;
import org.examplexxx.trainlog.constant.JwtClaimsConstant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.examplexxx.trainlog.constant.ChatConcurrencyConstant.*;

/** One bounded FIFO and one in-flight send per physical connection. */
@Component
public class ChatConnectionRegistry {
    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, Connection>> users = new ConcurrentHashMap<>();

    public boolean register(Long user, Session session) {
        session.getAsyncRemote().setSendTimeout(SEND_TIMEOUT_MILLIS);
        AtomicBoolean added = new AtomicBoolean();
        users.compute(user, (id, group) -> {
            if (group == null) group = new ConcurrentHashMap<>();
            if (group.size() < MAX_SESSIONS_PER_USER && session.isOpen()) {
                added.set(group.putIfAbsent(session.getId(), new Connection(user, session)) == null);
            }
            return group.isEmpty() ? null : group;
        });
        return added.get();
    }

    public void remove(Long user, Session session) {
        if (user == null || session == null) return;
        users.computeIfPresent(user, (id, group) -> {
            group.computeIfPresent(session.getId(), (key, entry) -> {
                if (entry.session != session) return entry;
                entry.stop();
                return null;
            });
            return group.isEmpty() ? null : group;
        });
    }

    public void send(Long user, Session session, String json) {
        var group = users.get(user);
        if (group == null) return;
        Connection c = group.get(session.getId());
        if (c != null && c.session == session) c.offer(json);
    }

    public void broadcast(Long user, String json) {
        var group = users.get(user);
        if (group != null) for (Connection c : group.values()) c.offer(json);
    }

    public boolean hasConnections(Long user) {
        return users.containsKey(user);
    }

    /** 重置事务回滚时保留用户的现有连接。 */
    @TransactionalEventListener
    public void onPasswordReset(PasswordResetEvent event) {
        closeOlderSessions(event.userId(), event.version());
    }

    public void closeOlderSessions(Long user, int version) {
        var group = users.get(user);
        if (group == null) return;
        for (Connection connection : group.values()) {
            Object value = connection.session.getUserProperties().get(JwtClaimsConstant.PASSWORD_VERSION);
            if (!(value instanceof Integer current) || current < version) {
                close(user, connection.session, CloseReason.CloseCodes.VIOLATED_POLICY, "Authentication expired");
            }
        }
    }

    public void close(Long user, Session session, CloseReason.CloseCode code, String reason) {
        remove(user, session);
        try { session.close(new CloseReason(code, reason)); } catch (Exception ignored) {}
    }

    private final class Connection {
        private final Long user;
        private final Session session;
        private final ArrayDeque<String> queue = new ArrayDeque<>();
        private boolean sending, stopped;
        Connection(Long user, Session session) { this.user = user; this.session = session; }
        synchronized void stop() { stopped = true; queue.clear(); }
        void offer(String json) {
            String first = null;
            boolean overflow;
            synchronized (this) {
                if (stopped) return;
                Object expiry = session.getUserProperties().get("expiresAt");
                overflow = !session.isOpen() || (expiry instanceof Long time && time <= System.currentTimeMillis())
                        || queue.size() >= MAX_OUTBOUND_QUEUE;
                if (!overflow) {
                    queue.addLast(json);
                    if (!sending) { sending = true; first = queue.removeFirst(); }
                }
            }
            if (overflow) disconnect();
            else if (first != null) dispatch(first);
        }
        void dispatch(String json) {
            try {
                session.getAsyncRemote().sendText(json, result -> {
                    if (!result.isOK()) { disconnect(); return; }
                    String next;
                    synchronized (this) {
                        if (stopped) return;
                        next = queue.pollFirst();
                        if (next == null) sending = false;
                    }
                    if (next != null) dispatch(next);
                });
            } catch (RuntimeException ex) { disconnect(); }
        }
        void disconnect() { close(user, session, CloseReason.CloseCodes.TRY_AGAIN_LATER, "Reconnect and sync history"); }
    }
}
