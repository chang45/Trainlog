package org.examplexxx.trainlog.constant;

import java.time.Duration;
import java.util.Set;

public final class RequestConcurrencyConstant {
    private RequestConcurrencyConstant() {}
    public static final String HEADER = "X-Request-Id";
    public static final String PREFIX = "trainlog:request:";
    public static final String ID_PATTERN = "[A-Za-z0-9_-]{1,64}";
    public static final Duration LEASE = Duration.ofSeconds(15);
    public static final Duration COMPLETED_TTL = Duration.ofSeconds(60);
    public static final Set<String> WRITES = Set.of("POST", "PUT", "PATCH", "DELETE");
    // These routes already have domain-specific replay semantics or must remain freely repeatable.
    public static final Set<String> EXCLUDED = Set.of("/api/chat/send", "/api/chat/read",
            "/api/auth/logout", "/api/diet/recognize/async", "/api/diet/upload", "/api/assistant/chat");
}
