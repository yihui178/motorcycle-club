// core-service/src/main/java/com/example/core/listener/NotificationListener.java
package com.example.core.listener;

import com.example.core.config.RabbitMQConfig;
import com.example.core.controller.NotificationController;
import com.example.core.dto.NotificationDTO;
import com.example.core.dto.NotificationMessage;
import com.example.core.entity.Notification;
import com.example.core.service.NotificationService;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * RabbitMQ 消息监听器 - 消费通知消息
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

    private final NotificationService notificationService;
    private final ApplicationContext applicationContext;

    /**
     * 监听通知队列
     *
     * @param notificationMessage 通知消息
     * @param message             原始消息
     * @param channel             信道
     */
    @RabbitListener(queues = RabbitMQConfig.NOTIFICATION_QUEUE,ackMode = "MANUAL")
    public void handleNotification(NotificationMessage notificationMessage,
                                   Message message,
                                   Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();

        try {
            log.info("📨 收到通知消息: {}", notificationMessage);

            // 根据消息类型处理
            if (Boolean.TRUE.equals(notificationMessage.getIsBatch())) {
                // 批量通知
                handleBatchNotification(notificationMessage);
            } else {
                // 单个通知
                handleSingleNotification(notificationMessage);
            }

            // ✅ 手动确认消息
            channel.basicAck(deliveryTag, false);
            log.info("✅ 通知消息处理成功");

        } catch (Exception e) {
            log.error("❌ 通知消息处理失败", e);

            // ❌ 拒绝消息并重新入队（最多重试 3 次）
            Integer retryCount = getRetryCount(message);
            if (retryCount < 3) {
                log.warn("⚠️ 消息重新入队，当前重试次数: {}", retryCount + 1);
                // ✅ 更新重试次数
                message.getMessageProperties().setHeader("x-retry-count", retryCount + 1);
                channel.basicNack(deliveryTag, false, true);  // requeue = true
            } else {
                log.error("💀 消息重试次数超限，进入死信队列");
                channel.basicNack(deliveryTag, false, false);  // requeue = false
            }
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

        // 2️⃣ 推送给在线用户（SSE）
        try {
            NotificationController controller =
                    applicationContext.getBean(NotificationController.class);
            controller.sendToUser(msg.getUserId(), toDTO(notification));
        } catch (Exception e) {
            log.warn("⚠️ SSE 推送失败（用户可能离线）: userId={}", msg.getUserId());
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

        // 2️⃣ 推送给在线用户（SSE）
        try {
            NotificationController controller =
                    applicationContext.getBean(NotificationController.class);
            for (Notification notification : notifications) {
                try {
                    controller.sendToUser(notification.getUserId(), toDTO(notification));
                } catch (Exception e) {
                    log.debug("用户 {} 离线，跳过 SSE 推送", notification.getUserId());
                }
            }
        } catch (Exception e) {
            log.warn("⚠️ 批量 SSE 推送部分失败: {}", e.getMessage());
        }

        log.info("✅ 批量通知处理完成: {} 位用户, title={}", userIds.size(), msg.getTitle());
    }

    /**
     * 获取消息重试次数
     */
    private Integer getRetryCount(Message message) {
        // 从消息头获取重试次数
        Object header = message.getMessageProperties().getHeader("x-retry-count");
        if (header instanceof Integer) {
            return (Integer) header;
        } else if (header instanceof Long) {
            return ((Long) header).intValue();
        }
        return 0;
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