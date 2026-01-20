// core-service/src/main/java/com/example/core/dto/NotificationMessage.java
package com.example.core.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 通知消息 DTO
 * 用于 RocketMQ 消息传递
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 单个用户ID (用于单条通知)
     */
    private Long userId;

    /**
     * 批量用户ID列表 (用于批量通知)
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
     * 通知类型: SYSTEM, ACTIVITY, COURSE, NEWS
     */
    private String type;

    /**
     * 创建单条通知消息
     */
    public static NotificationMessage single(Long userId, String title, String content, String type) {
        NotificationMessage msg = new NotificationMessage();
        msg.setUserId(userId);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setType(type);
        return msg;
    }

    /**
     * 创建批量通知消息
     */
    public static NotificationMessage batch(List<Long> userIds, String title, String content, String type) {
        NotificationMessage msg = new NotificationMessage();
        msg.setUserIds(userIds);
        msg.setTitle(title);
        msg.setContent(content);
        msg.setType(type);
        return msg;
    }
}