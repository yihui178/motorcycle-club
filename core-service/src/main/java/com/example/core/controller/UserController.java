package com.example.core.controller;
import com.example.common.result.HttpResult;
import com.example.core.entity.User;
import com.example.core.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
/**
 * 用户信息控制器（供其他服务调用）
 * @author yihui
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
@Tag(name = "用户信息", description = "用户信息查询接口（供其他服务调用）")
public class UserController {
    private final UserService userService;
    /**
     * 根据用户ID获取用户名
     */
    @GetMapping("/{id}/name")
    @Operation(summary = "根据用户ID获取用户名")
    public String getUserNameById(@PathVariable Long id) {
        try {
            User user = userService.getById(id);
            if (user != null) {
                log.info("✅ 获取用户名成功: userId={}, name={}", id, user.getName());
                return user.getName();
            }
            log.warn("⚠️ 用户不存在: userId={}", id);
            return "未知用户";
        } catch (Exception e) {
            log.error("❌ 获取用户名失败: userId={}", id, e);
            return "未知用户";
        }
    }
    /**
     * 根据用户ID获取用户信息
     */
    @GetMapping("/{id}/info")
    @Operation(summary = "根据用户ID获取用户信息")
    public HttpResult<Map<String, Object>> getUserInfoById(@PathVariable Long id) {
        try {
            User user = userService.getById(id);
            if (user == null) {
                log.warn("⚠️ 用户不存在: userId={}", id);
                return HttpResult.error(404, "用户不存在");
            }

            Map<String, Object> userInfo = new HashMap<>();
            userInfo.put("id", user.getId());
            userInfo.put("name", user.getName());
            userInfo.put("email", user.getEmail());
            userInfo.put("age", user.getAge());
            userInfo.put("role", user.getRole());

            log.info("✅ 获取用户信息成功: userId={}, name={}", id, user.getName());
            return HttpResult.ok(userInfo);
        } catch (Exception e) {
            log.error("❌ 获取用户信息失败: userId={}", id, e);
            return HttpResult.error(500, "获取用户信息失败");
        }
    }
    /**
     * 检查用户是否为管理员
     */
    @GetMapping("/{userId}/is-admin")
    @Operation(summary = "检查用户是否为管理员")
    public HttpResult<Boolean> isAdmin(@PathVariable Long userId) {
        try {
            User user = userService.getById(userId);
            if (user == null) {
                log.warn("⚠️ 用户不存在: userId={}", userId);
                return HttpResult.ok(false);
            }

            boolean isAdmin = "admin".equals(user.getRole()) || "super".equals(user.getRole());
            log.info("✅ 检查管理员状态: userId={}, isAdmin={}", userId, isAdmin);
            return HttpResult.ok(isAdmin);
        } catch (Exception e) {
            log.error("❌ 检查管理员状态失败: userId={}", userId, e);
            return HttpResult.ok(false);
        }
    }
    /**
     * 获取所有管理员的用户ID
     */
    @GetMapping("/admin-user-ids")
    @Operation(summary = "获取所有管理员的用户ID")
    public HttpResult<List<Long>> getAdminUserIds() {
        try {
            List<Long> adminIds = userService.lambdaQuery()
                    .in(User::getRole, "admin", "super")
                    .list()
                    .stream()
                    .map(User::getId)
                    .toList();

            log.info("✅ 获取管理员用户ID成功: count={}", adminIds.size());
            return HttpResult.ok(adminIds);
        } catch (Exception e) {
            log.error("❌ 获取管理员用户ID失败", e);
            return HttpResult.error(500, "获取管理员用户ID失败");
        }
    }
    /**
     * 获取所有用户的简化信息（供其他服务调用）
     */
    @GetMapping("/simple-list")
    @Operation(summary = "获取所有用户的简化信息")
    public HttpResult<List<Map<String, Object>>> getSimpleUserList() {
        try {
            List<Map<String, Object>> result = userService.list()
                    .stream()
                    .map(user -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("id", user.getId());
                        map.put("name", user.getName());
                        map.put("email", user.getEmail());
                        return map;
                    })
                    .toList();

            log.info("✅ 获取用户简化列表成功: count={}", result.size());
            return HttpResult.ok(result);
        } catch (Exception e) {
            log.error("❌ 获取用户简化列表失败", e);
            return HttpResult.error(500, "获取用户简化列表失败");
        }
    }
}