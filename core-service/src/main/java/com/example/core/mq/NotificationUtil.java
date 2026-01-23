package com.example.core.mq;

import com.example.core.entity.Role;
import com.example.core.entity.UserRole;
import com.example.core.service.RoleService;
import com.example.core.service.UserRoleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 通知工具类（业务封装层）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationUtil {

    private final NotificationProducer notificationProducer;
    private final RoleService roleService;
    private final UserRoleService userRoleService;

    // ========== 基础方法（简单转发）==========

    /**
     * 发送单条通知
     */
    public void send(Long userId, String title, String content, String type) {
        notificationProducer.sendNotification(userId, title, content, type);
    }

    /**
     * 批量发送通知
     */
    public void batchSend(List<Long> userIds, String title, String content, String type) {
        notificationProducer.batchSendNotifications(userIds, title, content, type);
    }

    // ========== 业务封装（处理"谁"的问题）==========

    /**
     * ✅ 通知所有会员（需要传入会员用户ID列表）
     */
    public void notifyAllMembers(List<Long> memberUserIds, String title, String content, String type) {
        if (memberUserIds != null && !memberUserIds.isEmpty()) {
            batchSend(memberUserIds, title, content, type);
        }
    }

    /**
     * 通知所有管理员
     */
    public void notifyAllAdmins(String title, String content, String type) {
        List<Long> adminUserIds = getAllAdminUserIds();
        if (!adminUserIds.isEmpty()) {
            batchSend(adminUserIds, title, content, type);
        }
    }

    /**
     * 获取所有管理员用户ID
     */
    private List<Long> getAllAdminUserIds() {
        List<Role> adminRoles = roleService.lambdaQuery()
                .in(Role::getCode, "admin", "super")
                .list();

        if (adminRoles.isEmpty()) {
            return List.of();
        }

        List<Long> adminRoleIds = adminRoles.stream()
                .map(Role::getId)
                .toList();

        return userRoleService.lambdaQuery()
                .in(UserRole::getRoleId, adminRoleIds)
                .list()
                .stream()
                .map(UserRole::getUserId)
                .distinct()
                .toList();
    }
}