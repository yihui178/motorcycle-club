// core-service/src/main/java/com/example/core/service/impl/NotificationServiceImpl.java
package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.result.HttpResult;
import com.example.core.config.RabbitMQConfig;
import com.example.core.dto.NotificationDTO;
import com.example.core.dto.NotificationMessage;
import com.example.core.entity.Notification;
import com.example.core.mapper.NotificationMapper;
import com.example.core.service.NotificationService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification>
        implements NotificationService {

    private final NotificationMapper notificationMapper;
    private final RabbitTemplate rabbitTemplate;

    // ========== 查询接口实现（保持不变）==========

    @Override
    public PageInfo<NotificationDTO> pageNotifications(Long userId, int page, int pageSize) {
        PageHelper.startPage(page, pageSize);
        List<Notification> list = this.lambdaQuery()
                .eq(Notification::getUserId, userId)
                .orderByDesc(Notification::getCreateTime)
                .list();

        PageInfo<Notification> pageInfo = new PageInfo<>(list);
        PageInfo<NotificationDTO> dtoPage = new PageInfo<>();

        dtoPage.setList(list.stream().map(this::toDTO).collect(Collectors.toList()));
        dtoPage.setPageNum(pageInfo.getPageNum());
        dtoPage.setPageSize(pageInfo.getPageSize());
        dtoPage.setTotal(pageInfo.getTotal());
        dtoPage.setPages(pageInfo.getPages());

        return dtoPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> markAsRead(Long notificationId, Long userId) {
        Notification notification = this.getById(notificationId);
        if (notification == null || !notification.getUserId().equals(userId)) {
            return HttpResult.error(404, "通知不存在或无权操作");
        }

        notification.setIsRead(true);
        this.updateById(notification);
        return HttpResult.ok("已标记为已读");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> markAllAsRead(Long userId) {
        this.lambdaUpdate()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, false)
                .set(Notification::getIsRead, true)
                .update();
        return HttpResult.ok("全部已标记为已读");
    }

    @Override
    public int getUnreadCount(Long userId) {
        return notificationMapper.countUnreadByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> clearAllByUserId(Long userId) {
        this.lambdaUpdate().eq(Notification::getUserId, userId).remove();
        return HttpResult.ok("清空成功");
    }

    // ========== 发送接口（改为异步）==========

    /**
     * 发送通知（异步）
     */
    @Override
    public void sendNotificationAsync(Long userId, String title, String content, String type) {
        try {
            NotificationMessage message = NotificationMessage.single(userId, title, content, type);

            // 发送到 RabbitMQ
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    "notification.single",  // Routing Key
                    message

            );

            log.info("✅ 异步通知消息已发送: userId={}, title={}", userId, title);
        } catch (Exception e) {
            log.error("❌ 发送异步通知失败: userId={}, title={}", userId, title, e);
        }
    }

    /**
     * 批量发送通知（异步）
     */
    @Override
    public void batchSendNotificationsAsync(List<Long> userIds, String title,
                                            String content, String type) {
        if (userIds == null || userIds.isEmpty()) {
            log.warn("⚠️ 批量发送通知失败：用户ID列表为空");
            return;
        }

        try {
            NotificationMessage message = NotificationMessage.batch(userIds, title, content, type);

            // 发送到 RabbitMQ
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.NOTIFICATION_EXCHANGE,
                    "notification.batch",  // Routing Key
                    message
            );

            log.info("✅ 批量异步通知消息已发送: {} 位用户, title={}", userIds.size(), title);
        } catch (Exception e) {
            log.error("❌ 发送批量异步通知失败: {} 位用户, title={}", userIds.size(), title, e);
        }
    }

    // ========== 私有辅助方法 ==========

    private NotificationDTO toDTO(Notification notification) {
        NotificationDTO dto = new NotificationDTO();
        BeanUtils.copyProperties(notification, dto);
        return dto;
    }
}