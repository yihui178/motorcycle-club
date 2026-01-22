package com.example.core.controller;

import com.example.common.result.HttpResult;
import com.example.common.utils.RequestUtils;
import com.example.core.dto.NotificationDTO;
import com.example.core.service.NotificationService;
import com.github.pagehelper.PageInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@RestController
@RequestMapping("/notification")
@RequiredArgsConstructor
@Tag(name = "通知管理")
public class NotificationController {

    private final NotificationService notificationService;
    private final Map<Long, SseEmitter> sseEmitters = new ConcurrentHashMap<>();

    // 🔥 新增：配置 SSE 超时时间（1小时）
    private static final Long SSE_TIMEOUT = 180000L;

    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "建立 SSE 连接")
    public SseEmitter subscribe(HttpServletRequest request) {
        String userIdHeader = request.getHeader("X-User-Id");
        if (userIdHeader == null || userIdHeader.isEmpty()) {
            log.error("未找到 X-User-Id header");
            throw new RuntimeException("未授权访问");
        }

        Long userId = Long.valueOf(userIdHeader);

        // 🔥 修改：关闭旧连接
        SseEmitter oldEmitter = sseEmitters.get(userId);
        if (oldEmitter != null) {
            try {
                oldEmitter.complete();
                log.info("关闭用户 {} 的旧连接", userId);
            } catch (Exception e) {
                log.warn("关闭旧连接失败: {}", e.getMessage());
            }
        }

        log.info("用户 {} 建立 SSE 连接", userId);

        // 🔥 修改：使用长超时
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT);
        sseEmitters.put(userId, emitter);

        emitter.onCompletion(() -> {
            sseEmitters.remove(userId);
            log.info("用户 {} SSE 连接关闭", userId);
        });

        emitter.onTimeout(() -> {
            sseEmitters.remove(userId);
            log.warn("用户 {} SSE 连接超时", userId);
        });

        emitter.onError(throwable -> {
            sseEmitters.remove(userId);
            log.error("用户 {} SSE 连接错误: {}", userId, throwable.getMessage());
        });

        try {
            // 🔥 修改：发送详细连接信息
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of(
                            "message", "连接成功",
                            "userId", userId,
                            "timestamp", System.currentTimeMillis(),
                            "timeout", SSE_TIMEOUT
                    )));

            log.info("用户 {} SSE 连接建立成功，超时时间: {}ms", userId, SSE_TIMEOUT);

        } catch (IOException e) {
            sseEmitters.remove(userId);
            log.error("发送初始消息失败: {}", e.getMessage());
            throw new RuntimeException("发送初始消息失败", e);
        }

        return emitter;
    }

    public void sendToUser(Long userId, NotificationDTO notification) {
        SseEmitter emitter = sseEmitters.get(userId);
        if (emitter == null) {
            log.debug("用户 {} 没有活跃的 SSE 连接，通知将在下次连接时获取", userId); // 🔥 修改
            return;
        }

        try {
            emitter.send(SseEmitter.event().name("notification").data(notification));
            log.info("成功推送通知给用户 {}: {}", userId, notification.getTitle()); // 🔥 修改
        } catch (IOException e) {
            log.error("推送通知失败，移除用户 {} 的连接", userId);
            sseEmitters.remove(userId);
        }
    }

    // ========== 以下接口保持不变 ==========

    @GetMapping("/page")
    @Operation(summary = "分页查询通知")
    public HttpResult<PageInfo<NotificationDTO>> page(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            HttpServletRequest request) {
        return HttpResult.ok(notificationService.pageNotifications(
                RequestUtils.getCurrentUserId(request), page, pageSize));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "获取未读数量")
    public HttpResult<Integer> getUnreadCount(HttpServletRequest request) {
        return HttpResult.ok(notificationService.getUnreadCount(
                RequestUtils.getCurrentUserId(request)));
    }

    @PostMapping("/mark-read")
    @Operation(summary = "标记为已读")
    public HttpResult<String> markAsRead(@RequestBody Map<String, Long> body,
                                         HttpServletRequest request) {
        return notificationService.markAsRead(body.get("id"),
                RequestUtils.getCurrentUserId(request));
    }

    @PostMapping("/mark-all-read")
    @Operation(summary = "全部标记为已读")
    public HttpResult<String> markAllAsRead(HttpServletRequest request) {
        return notificationService.markAllAsRead(
                RequestUtils.getCurrentUserId(request));
    }

    @PostMapping("/clear")
    @Operation(summary = "清空当前用户的所有通知")
    public HttpResult<String> clearAll(HttpServletRequest request) {
        return notificationService.clearAllByUserId(
                RequestUtils.getCurrentUserId(request));
    }
}