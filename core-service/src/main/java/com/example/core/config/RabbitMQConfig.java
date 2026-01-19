// core-service/src/main/java/com/example/core/config/RabbitMQConfig.java
package com.example.core.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 配置类
 * 定义交换机、队列、绑定关系
 */
@Slf4j
@Configuration
public class RabbitMQConfig {

    // ========== 常量定义 ==========
    public static final String NOTIFICATION_EXCHANGE = "notification.topic.exchange";
    public static final String NOTIFICATION_QUEUE = "notification.queue";
    public static final String NOTIFICATION_ROUTING_KEY = "notification.#";

    // 死信队列
    public static final String NOTIFICATION_DLX_EXCHANGE = "notification.dlx.exchange";
    public static final String NOTIFICATION_DLX_QUEUE = "notification.dlx.queue";
    public static final String NOTIFICATION_DLX_ROUTING_KEY = "notification.dlx";

    // ========== 交换机 ==========

    /**
     * 主题交换机（支持通配符路由）
     */
    @Bean
    public TopicExchange notificationExchange() {
        return ExchangeBuilder
                .topicExchange(NOTIFICATION_EXCHANGE)
                .durable(true)  // 持久化
                .build();
    }

    /**
     * 死信交换机
     */
    @Bean
    public DirectExchange notificationDlxExchange() {
        return ExchangeBuilder
                .directExchange(NOTIFICATION_DLX_EXCHANGE)
                .durable(true)
                .build();
    }

    // ========== 队列 ==========

    /**
     * 通知队列（配置死信队列）
     */
    @Bean
    public Queue notificationQueue() {
        return QueueBuilder
                .durable(NOTIFICATION_QUEUE)
                // 配置死信队列
                .deadLetterExchange(NOTIFICATION_DLX_EXCHANGE)
                .deadLetterRoutingKey(NOTIFICATION_DLX_ROUTING_KEY)
                // 消息 TTL（可选，30 分钟）
                .ttl(1800000)
                .build();
    }

    /**
     * 死信队列（存储失败消息）
     */
    @Bean
    public Queue notificationDlxQueue() {
        return QueueBuilder
                .durable(NOTIFICATION_DLX_QUEUE)
                .build();
    }

    // ========== 绑定关系 ==========

    /**
     * 绑定主队列到交换机
     */
    @Bean
    public Binding notificationBinding() {
        return BindingBuilder
                .bind(notificationQueue())
                .to(notificationExchange())
                .with(NOTIFICATION_ROUTING_KEY);
    }

    /**
     * 绑定死信队列到死信交换机
     */
    @Bean
    public Binding notificationDlxBinding() {
        return BindingBuilder
                .bind(notificationDlxQueue())
                .to(notificationDlxExchange())
                .with(NOTIFICATION_DLX_ROUTING_KEY);
    }

    // ========== RabbitTemplate ==========

    /**
     * 配置 RabbitTemplate（使用 JSON 序列化）
     */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);

        // 使用 JSON 序列化
        template.setMessageConverter(new Jackson2JsonMessageConverter());

        // 发送确认回调
        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (ack) {
                log.debug("✅ 消息发送成功: {}", correlationData);
            } else {
                log.error("❌ 消息发送失败: {}, 原因: {}", correlationData, cause);
            }
        });

        // 消息退回回调
        template.setReturnsCallback(returned -> {
            log.error("❌ 消息被退回: exchange={}, routingKey={}, message={}",
                    returned.getExchange(),
                    returned.getRoutingKey(),
                    returned.getMessage());
        });

        return template;
    }

    /**
     * 配置监听容器工厂（使用 JSON 反序列化）
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory =
                new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(new Jackson2JsonMessageConverter());
        return factory;
    }
}