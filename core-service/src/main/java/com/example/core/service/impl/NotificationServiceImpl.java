// core-service/src/main/java/com/example/core/service/impl/NotificationServiceImpl.java
package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.result.HttpResult;
import com.example.core.dto.NotificationDTO;
import com.example.core.entity.Notification;
import com.example.core.mapper.NotificationMapper;
import com.example.core.service.NotificationService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationContext;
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
    private final ApplicationContext applicationContext;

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
    public void sendNotification(Long userId, String title, String content, String type) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setType(type);
        notification.setIsRead(false);
        this.save(notification);

        // SSE 推送（如果有连接）
        try {
            applicationContext.getBean(com.example.core.controller.NotificationController.class)
                    .sendToUser(userId, toDTO(notification));
        } catch (Exception e) {
            log.warn("SSE 推送失败: userId={}", userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchSendNotifications(List<Long> userIds, String title, String content, String type) {
        if (userIds == null || userIds.isEmpty()) {
            log.warn("⚠️ 批量发送通知失败：用户ID列表为空");
            return;
        }

        List<Notification> notifications = userIds.stream()
                .map(userId -> {
                    Notification notification = new Notification();
                    notification.setUserId(userId);
                    notification.setTitle(title);
                    notification.setContent(content);
                    notification.setType(type);
                    notification.setIsRead(false);
                    return notification;
                })
                .collect(Collectors.toList());

        this.saveBatch(notifications);
        log.info("✅ 批量通知已保存: {} 位用户, title={}", userIds.size(), title);

        // SSE 推送
        try {
            var controller = applicationContext.getBean(
                    com.example.core.controller.NotificationController.class
            );
            for (Notification notification : notifications) {
                controller.sendToUser(notification.getUserId(), toDTO(notification));
            }
        } catch (Exception e) {
            log.warn("批量 SSE 推送部分失败: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> clearAllByUserId(Long userId) {
        this.lambdaUpdate().eq(Notification::getUserId, userId).remove();
        return HttpResult.ok("清空成功");
    }

    private NotificationDTO toDTO(Notification notification) {
        NotificationDTO dto = new NotificationDTO();
        BeanUtils.copyProperties(notification, dto);
        return dto;
    }
}