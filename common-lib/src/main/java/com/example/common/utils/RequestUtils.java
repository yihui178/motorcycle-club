package com.example.common.utils;
import jakarta.servlet.http.HttpServletRequest;
/**
 * 请求工具类 - 支持微服务架构
 * 优先从网关传递的请求头获取用户信息
 */
public class RequestUtils {

    /**
     * 从 Request 获取当前用户 ID（严格模式）
     * 优先从网关传递的请求头获取
     */
    public static Long getCurrentUserId(HttpServletRequest request) {
        // 1. 尝试从网关传递的请求头获取
        String userIdHeader = request.getHeader("X-User-Id");
        if (userIdHeader != null && !userIdHeader.isEmpty()) {
            try {
                return Long.parseLong(userIdHeader);
            } catch (NumberFormatException e) {
                throw new RuntimeException("用户ID格式错误");
            }
        }

        // 2. 兼容直连服务的情况（从 Request Attribute 获取）
        Object userIdObj = request.getAttribute("userId");
        if (userIdObj != null) {
            return (Long) userIdObj;
        }

        throw new RuntimeException("用户未登录");
    }

    /**
     * 从 Request 安全获取用户 ID（不抛异常）
     */
    public static Long getCurrentUserIdSafely(HttpServletRequest request) {
        try {
            // 1. 尝试从网关传递的请求头获取
            String userIdHeader = request.getHeader("X-User-Id");
            if (userIdHeader != null && !userIdHeader.isEmpty()) {
                return Long.parseLong(userIdHeader);
            }

            // 2. 兼容直连服务的情况
            Object userIdObj = request.getAttribute("userId");
            return userIdObj != null ? (Long) userIdObj : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从 Request 获取用户名
     */
    public static String getCurrentUsername(HttpServletRequest request) {
        // 1. 尝试从网关传递的请求头获取
        String usernameHeader = request.getHeader("X-Username");
        if (usernameHeader != null && !usernameHeader.isEmpty()) {
            return usernameHeader;
        }

        // 2. 兼容直连服务的情况
        Object usernameObj = request.getAttribute("username");
        return usernameObj != null ? (String) usernameObj : null;
    }
}