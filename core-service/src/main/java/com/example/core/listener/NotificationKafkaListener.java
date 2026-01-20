// core-service/src/main/java/com/example/core/listener/NotificationKafkaListener.java
package com.example.core.listener;

import com.example.core.config.KafkaConfig;
import com.example.core.controller.NotificationController;
import com.example.core.dto.NotificationDTO;
import com.example.core.dto.NotificationMessage;
import com.example.core.entity.Notification;
import com.example.core.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Kafka 通知消息监听器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationKafkaListener {

    private final NotificationService notificationService;
    private final ApplicationContext applicationContext;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 监听通知主题
     */
    @KafkaListener(
            topics = KafkaConfig.NOTIFICATION_TOPIC,
            groupId = "notification-group"
    )
    public void handleNotification(String message, Acknowledgment acknowledgment) {
        try {
            log.info("📨 收到 Kafka 通知消息: {}", message);

            // 反序列化消息
            NotificationMessage notificationMessage = objectMapper.readValue(
                    message,
                    NotificationMessage.class
            );

            // 根据类型处理
            if (Boolean.TRUE.equals(notificationMessage.getIsBatch())) {
                handleBatchNotification(notificationMessage);
            } else {
                handleSingleNotification(notificationMessage);
            }

            // ✅ 手动提交偏移量
            acknowledgment.acknowledge();
            log.info("✅ Kafka 通知消息处理成功");

        } catch (Exception e) {
            log.error("❌ Kafka 通知消息处理失败", e);
            // Kafka 会自动重试（根据配置）
        }
    }

    /**
     * 处理单个用户通知
     */
    private void handleSingleNotification(NotificationMessage msg) {
        // 1️⃣ 保存到数据库
        Notification notification = new Notification();
        notification.setUserId(msg.getUserId());
        notification.setTitle(msg.getTitle());
        notification.setContent(msg.getContent());
        notification.setType(msg.getType());
        notification.setIsRead(false);
        notificationService.save(notification);

        // 2️⃣ SSE 推送
        try {
            NotificationController controller =
                    applicationContext.getBean(NotificationController.class);
            controller.sendToUser(msg.getUserId(), toDTO(notification));
        } catch (Exception e) {
            log.debug("用户 {} 离线，跳过 SSE 推送", msg.getUserId());
        }

        log.info("✅ 单个通知处理完成: userId={}, title={}", msg.getUserId(), msg.getTitle());
    }

    /**
     * 处理批量通知
     */
    private void handleBatchNotification(NotificationMessage msg) {
        List<Long> userIds = msg.getUserIds();
        if (userIds == null || userIds.isEmpty()) {
            log.warn("⚠️ 批量通知用户列表为空");
            return;
        }

        // 1️⃣ 批量保存到数据库
        List<Notification> notifications = new ArrayList<>();
        for (Long userId : userIds) {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setTitle(msg.getTitle());
            notification.setContent(msg.getContent());
            notification.setType(msg.getType());
            notification.setIsRead(false);
            notifications.add(notification);
        }
        notificationService.saveBatch(notifications);

        // 2️⃣ SSE 推送
        try {
            NotificationController controller =
                    applicationContext.getBean(NotificationController.class);
            for (Notification notification : notifications) {
                try {
                    controller.sendToUser(notification.getUserId(), toDTO(notification));
                } catch (Exception e) {
                    log.debug("用户 {} 离线，跳过推送", notification.getUserId());
                }
            }
        } catch (Exception e) {
            log.warn("⚠️ 批量 SSE 推送部分失败: {}", e.getMessage());
        }

        log.info("✅ 批量通知处理完成: {} 位用户, title={}", userIds.size(), msg.getTitle());
    }

    /**
     * Entity 转 DTO
     */
    private NotificationDTO toDTO(Notification notification) {
        NotificationDTO dto = new NotificationDTO();
        BeanUtils.copyProperties(notification, dto);
        return dto;
    }
}