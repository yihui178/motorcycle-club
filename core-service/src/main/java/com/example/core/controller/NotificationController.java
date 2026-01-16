// core-service/src/main/java/com/example/core/controller/NotificationController.java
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

    @GetMapping(value = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "建立 SSE 连接")
    public SseEmitter subscribe(HttpServletRequest request) {
        String userIdHeader = request.getHeader("X-User-Id");

        if (userIdHeader == null || userIdHeader.isEmpty()) {
            log.error("未找到 X-User-Id header");
            throw new RuntimeException("未授权访问");
        }

        Long userId = Long.valueOf(userIdHeader);
        log.info("用户 {} 建立 SSE 连接", userId);

        SseEmitter emitter = new SseEmitter(1800000L);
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
            emitter.send(SseEmitter.event().name("connect").data("连接成功"));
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
            log.debug("用户 {} 没有活跃的 SSE 连接", userId);
            return;
        }

        try {
            emitter.send(SseEmitter.event().name("notification").data(notification));
            log.info("成功推送通知给用户 {}", userId);
        } catch (IOException e) {
            log.error("推送通知失败，移除用户 {} 的连接", userId);
            sseEmitters.remove(userId);
        }
    }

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
        return notificationService.markAllAsRead(RequestUtils.getCurrentUserId(request));
    }

    @PostMapping("/clear")
    @Operation(summary = "清空当前用户的所有通知")
    public HttpResult<String> clearAll(HttpServletRequest request) {
        return notificationService.clearAllByUserId(RequestUtils.getCurrentUserId(request));
    }
}