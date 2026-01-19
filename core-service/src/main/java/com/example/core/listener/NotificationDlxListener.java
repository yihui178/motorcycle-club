// core-service/src/main/java/com/example/core/listener/NotificationDlxListener.java
package com.example.core.listener;

import com.example.core.config.RabbitMQConfig;
import com.example.core.dto.NotificationMessage;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 死信队列监听器 - 处理失败消息
 */
@Slf4j
@Component
public class NotificationDlxListener {

    @RabbitListener(queues = RabbitMQConfig.NOTIFICATION_DLX_QUEUE,ackMode = "MANUAL")
    public void handleDeadLetter(NotificationMessage notificationMessage,
                                 Message message,
                                 Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();

        try {
            log.error("💀 死信队列收到消息: {}", notificationMessage);

            // TODO: 可以执行以下操作
            // 1. 发送告警邮件给运维
            // 2. 记录到专门的失败日志表
            // 3. 推送到监控系统（如 Prometheus）
            // 4. 人工介入处理

            // ✅ 确认消息
            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            log.error("❌ 死信消息处理失败", e);
            channel.basicNack(deliveryTag, false, false);
        }
    }
}