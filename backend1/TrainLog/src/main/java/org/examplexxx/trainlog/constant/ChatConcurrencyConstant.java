package org.examplexxx.trainlog.constant;

/** 聊天连接和发送协议限制。 */
public final class ChatConcurrencyConstant {
    private ChatConcurrencyConstant() {}
    public static final int MAX_CLIENT_ID_LENGTH = 64;
    public static final String CLIENT_ID_PATTERN = "[A-Za-z0-9_-]{1,64}";
    public static final int MAX_SESSIONS_PER_USER = 8;
    public static final int MAX_OUTBOUND_QUEUE = 100;
    public static final long SEND_TIMEOUT_MILLIS = 5000;
    public static final int MAX_FRAME_SIZE = 16384;
    public static final String REDIS_DELIVERY_CHANNEL = "trainlog:chat:delivery";
    public static final String CHAT = "CHAT";
    public static final String ACK = "ACK";
    public static final String ERROR = "ERROR";
}
