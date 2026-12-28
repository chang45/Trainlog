package org.examplexxx.trainlog.websocket;

/** 仅携带用户编号和新版本，供事务提交后关闭旧聊天连接。 */
public record PasswordResetEvent(Long userId, int version) {}
