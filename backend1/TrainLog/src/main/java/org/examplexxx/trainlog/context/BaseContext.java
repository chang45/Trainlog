package org.examplexxx.trainlog.context;

public class BaseContext {

    public static ThreadLocal<Long> threadLocal = new ThreadLocal<>();

    public static ThreadLocal<String> usernameThreadLocal = new ThreadLocal<>();

    /** 当前请求的原始 token，登出时用于加黑名单 */
    public static ThreadLocal<String> tokenThreadLocal = new ThreadLocal<>();

    /** 仅在鉴权成功后写入，防止改密请求使用其他设备刚更新的版本。 */
    private static final ThreadLocal<Integer> PASSWORD_VERSION = new ThreadLocal<>();

    public static void setPasswordVersion(int version) {
        PASSWORD_VERSION.set(version);
    }

    public static Integer getPasswordVersion() {
        return PASSWORD_VERSION.get();
    }

    /** 当前用户角色：USER / ADMIN */
    public static ThreadLocal<String> roleThreadLocal = new ThreadLocal<>();

    public static void setRole(String role) {
        roleThreadLocal.set(role);
    }

    public static String getRole() {
        return roleThreadLocal.get();
    }

    public static void removeRole() {
        roleThreadLocal.remove();
    }

    public static void setCurrentId(Long id) {
        threadLocal.set(id);
    }

    public static Long getCurrentId() {
        return threadLocal.get();
    }

    public static void removeCurrentId() {
        threadLocal.remove();
    }

    public static void setUsername(String username) {
        usernameThreadLocal.set(username);
    }

    public static String getUsername() {
        return usernameThreadLocal.get();
    }

    public static void removeUsername() {
        usernameThreadLocal.remove();
    }

    public static void setToken(String token) {
        tokenThreadLocal.set(token);
    }

    public static String getToken() {
        return tokenThreadLocal.get();
    }

    public static void removeToken() {
        tokenThreadLocal.remove();
    }

    /** 请求结束统一清理，避免线程池复用串数据 */
    public static void clear() {
        removeCurrentId();
        removeUsername();
        removeToken();
        PASSWORD_VERSION.remove();
        removeRole();
    }

}
