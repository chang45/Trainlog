package org.examplexxx.trainlog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.examplexxx.trainlog.constant.RedisKeyConstant;
import org.examplexxx.trainlog.entity.UserFriend;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.UserFriendMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Actual HTTP/Tomcat WebSocket and Redis Pub/Sub; only against disposable context database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.data.redis.database=15", "app.security.max-failures=2",
        "app.security.login-per-minute=200", "app.security.register-per-minute=200",
        "app.security.register-per-hour=200", "app.security.captcha-per-minute=200"
})
@EnabledIfEnvironmentVariable(named="TRAINLOG_LIVE_SMOKE", matches="true")
class LiveConcurrencySmokeTests {
    @DynamicPropertySource
    static void isolatedSecret(DynamicPropertyRegistry registry) {
        String secret = UUID.randomUUID().toString() + UUID.randomUUID();
        registry.add("trainlog.jwt.admin-secret-key", () -> secret);
    }
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired StringRedisTemplate redis;
    @Autowired UserFriendMapper friends;
    @Autowired AuthMapper users;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    record Response(int status, JsonNode body) { JsonNode data() { return body.path("data"); } }
    record Account(long id, String name, String password, String token, String tokenName) {}
    Response http(String method, String path, Account user, String requestId, Object data) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(Duration.ofSeconds(15));
        if (user != null) b.header(user.tokenName(), user.token());
        if (requestId != null) b.header("X-Request-Id", requestId);
        b.header("Content-Type", "application/json");
        var request = b.method(method, data == null ? HttpRequest.BodyPublishers.noBody() :
                HttpRequest.BodyPublishers.ofString(json.writeValueAsString(data))).build();
        var result = client.send(request, HttpResponse.BodyHandlers.ofString());
        return new Response(result.statusCode(), json.readTree(result.body()));
    }
    Map<String,Object> credentials(String name, String password) throws Exception {
        var r = http("GET", "/api/captcha", null, null, null);
        assertEquals(200, r.status());
        String id = r.data().path("id").asText(), code = redis.opsForValue().get(RedisKeyConstant.CAPTCHA + id);
        assertNotNull(code);
        return Map.of("username",name,"password",password,"captchaId",id,"captchaCode",code);
    }
    Account register() throws Exception {
        String name = "e2e_" + UUID.randomUUID().toString().replace("-","").substring(0,20);
        String password = UUID.randomUUID().toString();
        var result = http("POST", "/api/auth/register", null, null, credentials(name, password));
        assertEquals(200, result.status());
        assertEquals(0, result.body().path("code").asInt());
        var data = result.data();
        return new Account(data.path("user").path("id").asLong(),name,password,data.path("token").asText(),data.path("tokenName").asText());
    }
    class Socket implements WebSocket.Listener, AutoCloseable {
        final BlockingQueue<JsonNode> inbox = new LinkedBlockingQueue<>();
        final StringBuilder fragments = new StringBuilder();
        WebSocket socket;
        Socket(Account account) throws Exception {
            socket = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(URI.create("ws://127.0.0.1:"+port+"/ws/chat?token="+account.token()),this)
                    .get(10, TimeUnit.SECONDS);
        }
        @Override public void onOpen(WebSocket ws) { ws.request(1); }
        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence text, boolean last) {
            fragments.append(text);
            if (last) {
                try { inbox.add(json.readTree(fragments.toString())); }
                catch (Exception e) { throw new IllegalStateException(e); }
                fragments.setLength(0);
            }
            ws.request(1); return CompletableFuture.completedFuture(null);
        }
        void send(long to, String id, String content) throws Exception {
            socket.sendText(json.writeValueAsString(Map.of("type","CHAT","toUserId",to,
                    "clientMessageId",id,"content",content,"messageType","TEXT")), true).get(5,TimeUnit.SECONDS);
        }
        JsonNode await(String type, String id) throws Exception {
            long until = System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
            while (System.nanoTime()<until) {
                JsonNode frame = inbox.poll(200,TimeUnit.MILLISECONDS);
                if (frame != null && id.equals(frame.path("clientMessageId").asText())) {
                    if ("ERROR".equals(frame.path("type").asText())) fail("WebSocket returned ERROR "+frame.path("code").asInt());
                    if (type.equals(frame.path("type").asText())) return frame;
                }
            }
            throw new AssertionError("Missing WebSocket frame: "+type);
        }
        @Override public void close() { if (socket != null) socket.abort(); }
    }

    @Test void actualHttpAndMultiDeviceWebSocketReplayRecovery() throws Exception {
        String database = jdbc.queryForObject("SELECT DATABASE()",String.class);
        assertTrue(database != null && database.matches("trainlog_context_test_[a-z0-9_]+"), "Requires dedicated smoke database");
        // High fixture IDs prevent Redis Pub/Sub events from targeting any real local user's sockets.
        jdbc.execute("ALTER TABLE sys_user AUTO_INCREMENT="+(8_000_000_000L+ThreadLocalRandom.current().nextInt(100_000)));
        Account a = register(), b = register();
        String first = UUID.randomUUID().toString(), second = UUID.randomUUID().toString();
        try {
            var login = http("POST","/api/auth/login",null,null,credentials(a.name(),a.password()));
            assertEquals(200,login.status());
            assertEquals(2,users.findById(a.id()).getLoginCount());
            UserFriend rel = new UserFriend(); rel.setUserId(a.id());rel.setFriendId(b.id());rel.setStatus("ACCEPTED");
            rel.setCreatedAt(LocalDateTime.now());rel.setUpdatedAt(LocalDateTime.now());friends.insert(rel);
            long firstId,secondId;
            try (Socket sender = new Socket(a); Socket secondDevice = new Socket(a); Socket receiver = new Socket(b)) {
                sender.send(b.id(),first,"fixture-one");
                firstId=sender.await("ACK",first).path("id").asLong();
                assertTrue(firstId>0);
                assertEquals(firstId,secondDevice.await("CHAT",first).path("id").asLong());
                assertEquals(firstId,receiver.await("CHAT",first).path("id").asLong());
                secondDevice.send(b.id(),first,"fixture-one");
                assertEquals(firstId,secondDevice.await("ACK",first).path("id").asLong());
                var history = http("GET","/api/chat/history?friendId="+a.id(),b,null,null);
                assertEquals(1,history.data().size());
                receiver.close();
                sender.send(b.id(),second,"fixture-two");
                secondId=sender.await("ACK",second).path("id").asLong();
                try (Socket reconnect = new Socket(b)) {
                    var catchup = http("GET","/api/chat/history?friendId="+a.id()+"&afterId="+firstId,b,null,null);
                    assertEquals(1,catchup.data().size());
                    assertEquals(secondId,catchup.data().get(0).path("id").asLong());
                    assertEquals(200,http("POST","/api/chat/read?friendId="+a.id()+"&throughId="+firstId,b,null,null).status());
                    assertEquals(1,http("GET","/api/chat/unread",b,null,null).data().asInt());
                    assertEquals(200,http("POST","/api/chat/read?friendId="+a.id()+"&throughId="+secondId,b,null,null).status());
                    assertEquals(0,http("GET","/api/chat/unread",b,null,null).data().asInt());
                }
            }
            Map<String,Object> profile=Map.of("profileVersion",0,"heightCm",178,"weightKg",70,"age",22,"gender","MALE");
            String request=UUID.randomUUID().toString();
            assertEquals(200,http("PUT","/api/auth/profile",a,request,profile).status());
            assertEquals(409,http("PUT","/api/auth/profile",a,request,profile).status());
            assertEquals(409,http("PUT","/api/auth/profile",a,UUID.randomUUID().toString(),profile).status());
            assertEquals(1,http("GET","/api/auth/me",a,null,null).data().path("profileVersion").asInt());
            assertEquals(403,http("GET","/api/admin/operation-logs/metrics",a,null,null).status());
            users.updateRole(b.id(),"ADMIN");
            var metrics=http("GET","/api/admin/operation-logs/metrics",b,null,null);
            assertEquals(200,metrics.status());assertEquals(500,metrics.data().path("queueCapacity").asInt());
            assertEquals(401,http("POST","/api/auth/login",null,null,credentials(a.name(),"invalid")).status());
            assertEquals(423,http("POST","/api/auth/login",null,null,credentials(a.name(),"invalid")).status());
            assertEquals(423,http("POST","/api/auth/login",null,null,credentials(a.name(),a.password())).status());
        } finally {
            for(Account account:List.of(a,b)) {
                redis.delete(List.of(RedisKeyConstant.LOGIN_FAIL+account.name(),RedisKeyConstant.LOGIN_BLOCK+account.name(),
                        RedisKeyConstant.LOGIN_USER+account.name()));
            }
        }
    }
}
