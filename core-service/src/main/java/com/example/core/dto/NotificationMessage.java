// core-service/src/main/java/com/example/core/dto/NotificationMessage.java
package com.example.core.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * RabbitMQ 通知消息
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 接收用户 ID（单个用户）
     */
    private Long userId;

    /**
     * 接收用户 ID 列表（批量通知）
     */
    private List<Long> userIds;

    /**
     * 通知标题
     */
    private String title;

    /**
     * 通知内容
     */
    private String content;

    /**
     * 通知类型
     */
    private String type;

    /**
     * 是否批量通知
     */
    private Boolean isBatch;

    // ========== 构造方法 ==========

    /**
     * 单个用户通知
     */
    public static NotificationMessage single(Long userId, String title,
                                             String content, String type) {
        NotificationMessage message = new NotificationMessage();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setIsBatch(false);
        return message;
    }

    /**
     * 批量通知
     */
    public static NotificationMessage batch(List<Long> userIds, String title,
                                            String content, String type) {
        NotificationMessage message = new NotificationMessage();
        message.setUserIds(userIds);
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setIsBatch(true);
        return message;
    }
}