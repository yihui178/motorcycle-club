// core-service/src/main/java/com/example/core/config/KafkaConfig.java
package com.example.core.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Kafka 配置类
 */
@Configuration
public class KafkaConfig {

    /**
     * 通知主题名称
     */
    public static final String NOTIFICATION_TOPIC = "notification-topic";

    /**
     * 创建 Topic（如果不存在）
     */
    @Bean
    public NewTopic notificationTopic() {
        return TopicBuilder
                .name(NOTIFICATION_TOPIC)
                .partitions(3)          // 3 个分区（提高并发）
                .replicas(1)            // 副本数（单机环境用 1）
                .build();
    }
}