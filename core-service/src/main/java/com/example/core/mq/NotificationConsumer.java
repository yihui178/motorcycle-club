// core-service/src/main/java/com/example/core/mq/NotificationConsumer.java
package com.example.core.mq;

import com.example.core.dto.NotificationMessage;
import com.example.core.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * 通知消息消费者
 */
@Slf4j
@Component
@RocketMQMessageListener(
        topic = "TOPIC_NOTIFICATION",  // ✅ 直接写字符串
        consumerGroup = "notification-consumer-group"
)
@RequiredArgsConstructor
public class NotificationConsumer implements RocketMQListener<NotificationMessage> {

    private final NotificationService notificationService;

    @Override
    public void onMessage(NotificationMessage message) {
        try {
            log.info("📩 [MQ] 收到通知消息: userId={}, title={}",
                    message.getUserId(), message.getTitle());

            if (message.getUserId() != null) {
                notificationService.sendNotification(
                        message.getUserId(),
                        message.getTitle(),
                        message.getContent(),
                        message.getType()
                );
            } else if (message.getUserIds() != null && !message.getUserIds().isEmpty()) {
                notificationService.batchSendNotifications(
                        message.getUserIds(),
                        message.getTitle(),
                        message.getContent(),
                        message.getType()
                );
            }

            log.info("✅ [MQ] 处理通知消息成功");
        } catch (Exception e) {
            log.error("❌ [MQ] 处理通知消息失败", e);
            throw new RuntimeException("处理通知消息失败", e);
        }
    }
}