package com.quanta_ljz.labborrow.util;

public class UserContext {
    // ThreadLocal 专门用来存当前登录人的信息，每个请求互不干扰
    private static final ThreadLocal<Long> userIdHolder = new ThreadLocal<>();
    private static final ThreadLocal<String> roleHolder = new ThreadLocal<>();

    public static void setUserId(Long userId) { userIdHolder.set(userId); }
    public static Long getUserId() { return userIdHolder.get(); }

    public static void setRole(String role) { roleHolder.set(role); }
    public static String getRole() { return roleHolder.get(); }

    // 请求结束后必须清理，防止内存泄漏
    public static void clear() {
        userIdHolder.remove();
        roleHolder.remove();
    }
}