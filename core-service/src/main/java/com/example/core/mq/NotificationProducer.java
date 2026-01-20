// core-service/src/main/java/com/example/core/mq/NotificationProducer.java
package com.example.core.mq;
import com.example.core.dto.NotificationMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.stereotype.Component;
import java.util.List;
/**
 * 通知消息生产者（异步发送）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationProducer {
    private final RocketMQTemplate rocketMQTemplate;
    // 常量定义
    private static final String TOPIC = "TOPIC_NOTIFICATION";
    private static final String TAG_SINGLE = "SINGLE";
    private static final String TAG_BATCH = "BATCH";
    private static final int SEND_TIMEOUT = 5000;  // 超时时间 5 秒
    /**
     * 发送单条通知（异步）
     */
    public void sendNotification(Long userId, String title, String content, String type) {
        try {
            NotificationMessage message = NotificationMessage.single(userId, title, content, type);
            String destination = TOPIC + ":" + TAG_SINGLE;
            rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
                @Override
                public void onSuccess(SendResult sendResult) {
                    log.info("✅ [MQ] 发送单条通知成功: userId={}, title={}, msgId={}",
                            userId, title, sendResult.getMsgId());
                }
                @Override
                public void onException(Throwable e) {
                    log.error("❌ [MQ] 发送单条通知失败: userId={}, title={}",
                            userId, title, e);
                }
            }, SEND_TIMEOUT);
            log.debug("📤 [MQ] 已提交单条通知发送任务: userId={}, title={}", userId, title);
        } catch (Exception e) {
            log.error("❌ [MQ] 提交单条通知发送任务失败: userId={}", userId, e);
        }
    }
    /**
     * 批量发送通知（异步）
     */
    public void batchSendNotifications(List<Long> userIds, String title, String content, String type) {
        if (userIds == null || userIds.isEmpty()) {
            log.warn("⚠️ [MQ] 批量发送通知跳过：用户ID列表为空");
            return;
        }
        try {
            NotificationMessage message = NotificationMessage.batch(userIds, title, content, type);
            String destination = TOPIC + ":" + TAG_BATCH;
            rocketMQTemplate.asyncSend(destination, message, new SendCallback() {
                @Override
                public void onSuccess(SendResult sendResult) {
                    log.info("✅ [MQ] 批量发送通知成功: count={}, title={}, msgId={}",
                            userIds.size(), title, sendResult.getMsgId());
                }
                @Override
                public void onException(Throwable e) {
                    log.error("❌ [MQ] 批量发送通知失败: count={}, title={}",
                            userIds.size(), title, e);
                }
            }, SEND_TIMEOUT);
            log.info("📤 [MQ] 已提交批量通知发送任务: count={}, title={}", userIds.size(), title);
        } catch (Exception e) {
            log.error("❌ [MQ] 提交批量通知发送任务失败: count={}", userIds.size(), e);
        }
    }
}