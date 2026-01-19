// core-service/src/main/java/com/example/core/service/NotificationService.java
package com.example.core.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.common.result.HttpResult;
import com.example.core.dto.NotificationDTO;
import com.example.core.entity.Notification;
import com.github.pagehelper.PageInfo;

import java.util.List;

public interface NotificationService extends IService<Notification> {

    // ========== 查询接口 ==========

    PageInfo<NotificationDTO> pageNotifications(Long userId, int page, int pageSize);

    int getUnreadCount(Long userId);

    HttpResult<String> markAsRead(Long notificationId, Long userId);

    HttpResult<String> markAllAsRead(Long userId);

    HttpResult<String> clearAllByUserId(Long userId);

    // ========== 发送接口（改为异步）==========

    /**
     * 发送通知（异步，通过 RabbitMQ）
     */
    void sendNotificationAsync(Long userId, String title, String content, String type);

    /**
     * 批量发送通知（异步，通过 RabbitMQ）
     */
    void batchSendNotificationsAsync(List<Long> userIds, String title, String content, String type);
}