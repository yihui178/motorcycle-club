// core-service/src/main/java/com/example/core/dto/NotificationMessage.java
package com.example.core.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Kafka 通知消息 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 单个用户 ID
     */
    private Long userId;

    /**
     * 批量用户 ID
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
     * 是否批量
     */
    private Boolean isBatch;

    // ========== 便捷构造方法 ==========

    public static NotificationMessage single(Long userId, String title, String content, String type) {
        NotificationMessage msg = new NotificationMessage();
        msg.setUserId(userId);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setType(type);
        msg.setIsBatch(false);
        return msg;
    }

    public static NotificationMessage batch(List<Long> userIds, String title, String content, String type) {
        NotificationMessage msg = new NotificationMessage();
        msg.setUserIds(userIds);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setType(type);
        msg.setIsBatch(true);
        return msg;
    }
}