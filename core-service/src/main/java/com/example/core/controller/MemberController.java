package com.example.core.controller;
import com.example.common.result.HttpResult;
import com.example.common.utils.RequestUtils;
import com.example.core.dto.MemberDTO;
import com.example.core.entity.Member;
import com.example.core.entity.User;
import com.example.core.service.MemberService;
import com.example.core.service.UserService;
import com.github.pagehelper.PageInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
@Slf4j
@RestController
@RequestMapping("/member")
@RequiredArgsConstructor
@Tag(name = "会员管理", description = "会员的增删改查与分页接口")
public class MemberController {
    private final MemberService memberService;
    private final UserService userService;
    @GetMapping("/page")
    @Operation(summary = "分页查询会员")
    public HttpResult<PageInfo<MemberDTO>> page(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword) {
        return HttpResult.ok(memberService.pageMembersWithDTO(page, pageSize, keyword));
    }
    @PostMapping("/add")
    @Operation(summary = "新增会员")
    public HttpResult<String> add(@Valid @RequestBody MemberDTO dto) {
        return memberService.addMember(dto);
    }
    @PutMapping("/update")
    @Operation(summary = "更新会员")
    public HttpResult<String> update(@Valid @RequestBody MemberDTO dto) {
        return memberService.updateMember(dto);
    }
    @PostMapping("/delete")
    @Operation(summary = "删除会员")
    public HttpResult<String> delete(@RequestBody MemberDTO dto) {
        return memberService.deleteMember(dto.getId());
    }
    @GetMapping("/is-member")
    @Operation(summary = "检查当前用户是否为会员")
    public HttpResult<Boolean> isCurrentUserMember(HttpServletRequest request) {
        try {
            Long userId = RequestUtils.getCurrentUserIdSafely(request);
            if (userId == null) {
                log.warn("❌ 用户ID为空");
                return HttpResult.ok(false);
            }

            Boolean isMember = memberService.isUserMember(userId);
            log.info("✅ 检查会员状态: userId={}, isMember={}", userId, isMember);
            return HttpResult.ok(isMember);
        } catch (Exception e) {
            log.error("❌ 检查会员状态失败", e);
            return HttpResult.ok(false);
        }
    }
    /**
     * 获取所有会员的用户ID（供其他服务调用）
     */
    @GetMapping("/all-user-ids")
    @Operation(summary = "获取所有会员的用户ID")
    public List<Long> getAllMemberUserIds() {
        return memberService.list().stream()
                .map(Member::getUserId)
                .toList();
    }
    /**
     * 获取用户列表（用于会员管理选择用户）
     * 只返回还不是会员的用户
     */
    @GetMapping("/list-for-member")
    @Operation(summary = "获取用户列表（用于会员管理）")
    public HttpResult<List<Map<String, Object>>> listForMember() {
        try {
            // 1. 直接查询 user 表获取所有用户
            List<User> allUsers = userService.list();
            // 2. 查询已经是会员的用户ID
            List<Long> memberUserIds = memberService.list()
                    .stream()
                    .map(Member::getUserId)
                    .collect(Collectors.toList());
            // 3. 过滤掉已经是会员的用户
            List<Map<String, Object>> result = allUsers.stream()
                    .filter(user -> !memberUserIds.contains(user.getId()))
                    .map(user -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("id", user.getId());
                        map.put("name", user.getName());
                        map.put("email", user.getEmail());
                        return map;
                    })
                    .collect(Collectors.toList());
            log.info("获取用户列表成功：总用户数={}, 可选用户数={}", allUsers.size(), result.size());
            return HttpResult.ok(result);
        } catch (Exception e) {
            log.error("获取用户列表失败", e);
            return HttpResult.error(500, "获取用户列表失败: " + e.getMessage());
        }
    }
}