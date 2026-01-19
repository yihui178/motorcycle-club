package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.result.HttpResult;
import com.example.core.dto.MemberDTO;
import com.example.core.entity.Member;
import com.example.core.entity.Role;
import com.example.core.entity.UserRole;
import com.example.core.mapper.MemberMapper;
import com.example.core.service.MemberService;
import com.example.core.service.NotificationService;  // ✅ 添加本地通知服务
import com.example.core.service.RoleService;
import com.example.core.service.UserRoleService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 会员服务实现类
 * @author yihui
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberServiceImpl extends ServiceImpl<MemberMapper, Member>
        implements MemberService {

    private final MemberMapper memberMapper;
    private final CacheManager cacheManager;
    private final NotificationService notificationService;
    private final RoleService roleService;
    private final UserRoleService userRoleService;

    @Override
    public PageInfo<MemberDTO> pageMembersWithDTO(int page, int pageSize, String keyword) {
        PageHelper.startPage(page, pageSize);
        List<Member> list = memberMapper.selectByKeyword(keyword);
        PageInfo<Member> pageInfo = new PageInfo<>(list);
        return new PageInfo<>(
                pageInfo.getList().stream().map(this::toDTO).toList()
        ){{
            setPageNum(pageInfo.getPageNum());
            setPageSize(pageInfo.getPageSize());
            setTotal(pageInfo.getTotal());
            setPages(pageInfo.getPages());
        }};
    }

    @Override
    @CacheEvict(value = "user:member:status", key = "#dto.userId")
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> addMember(MemberDTO dto) {
        // 1. 检查是否已是会员
        if (this.lambdaQuery().eq(Member::getUserId, dto.getUserId()).exists()) {
            return HttpResult.error(400, "该用户已经是会员");
        }

        // 2. 保存会员信息
        if (!this.save(toEntity(dto))) {
            return HttpResult.error(500, "新增会员失败");
        }
        // 3. 异步发送欢迎通知给新会员（通过 RabbitMQ）
        try {
            notificationService.sendNotificationAsync(
                    dto.getUserId(),
                    "欢迎加入俱乐部！",
                    String.format(
                            "恭喜 %s 成为俱乐部正式会员！您现在可以参加各类活动、报名课程，享受会员专属权益。",
                            dto.getMemberName()
                    ),
                    "SYSTEM"
            );
            log.info("✅ 已提交欢迎通知任务: userId={}", dto.getUserId());
        } catch (Exception e) {
            log.error("❌ 提交欢迎通知任务失败", e);
        }
        // 4. 异步通知所有管理员（通过 RabbitMQ）
        try {
            List<Long> adminIds = getAllAdminUserIds();
            if (!adminIds.isEmpty()) {
                notificationService.batchSendNotificationsAsync(
                        adminIds,
                        "新会员加入",
                        String.format("新会员【%s】已加入俱乐部", dto.getMemberName()),
                        "SYSTEM"
                );
                log.info("✅ 已提交管理员通知任务: {} 位管理员", adminIds.size());
            }
        } catch (Exception e) {
            log.error("❌ 提交管理员通知任务失败", e);
        }
        return HttpResult.ok("新增成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> updateMember(MemberDTO dto) {
        if (dto.getId() == null) {
            return HttpResult.error(400, "会员ID不能为空");
        }
        Member member = this.getById(dto.getId());
        if (member == null) {
            return HttpResult.error(404, "会员不存在");
        }
        if (this.lambdaQuery()
                .eq(Member::getPhone, dto.getPhone())
                .ne(Member::getId, dto.getId())
                .exists()) {
            return HttpResult.error(400, "该手机号已被其他会员使用");
        }
        if (!this.updateById(toEntity(dto))) {
            return HttpResult.error(500, "更新会员失败");
        }
        return HttpResult.ok("更新成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> deleteMember(Long memberId) {
        if (memberId == null) {
            return HttpResult.error(400, "会员ID不能为空");
        }

        Member member = this.getById(memberId);
        if (member == null) {
            return HttpResult.error(404, "会员不存在");
        }

        if (!this.removeById(memberId)) {
            return HttpResult.error(500, "删除会员失败");
        }
        clearMemberCache(member.getUserId());
        // 异步发送会员资格取消通知（通过 RabbitMQ）
        try {
            notificationService.sendNotificationAsync(
                    member.getUserId(),
                    "会员资格已取消",
                    "您的俱乐部会员资格已被取消，如有疑问请联系管理员。",
                    "SYSTEM"
            );
            log.info("✅ 已提交取消通知任务: userId={}", member.getUserId());
        } catch (Exception e) {
            log.error("❌ 提交取消通知任务失败", e);
        }
        return HttpResult.ok("删除成功");
    }

    /**
     * 本地方法：直接查询数据库获取所有管理员ID
     */
    private List<Long> getAllAdminUserIds() {
        // 1. 查询管理员角色（admin 和 super）
        List<Role> adminRoles = roleService.lambdaQuery()
                .in(Role::getCode, "admin", "super")
                .list();

        if (adminRoles.isEmpty()) {
            log.warn("⚠️ 未找到管理员角色");
            return List.of();
        }

        // 2. 获取管理员角色的 ID 列表
        List<Long> adminRoleIds = adminRoles.stream()
                .map(Role::getId)
                .toList();

        // 3. 查询所有管理员的 userId
        return userRoleService.lambdaQuery()
                .in(UserRole::getRoleId, adminRoleIds)
                .list()
                .stream()
                .map(UserRole::getUserId)
                .distinct()
                .toList();
    }

    private void clearMemberCache(Long userId) {
        if (userId == null) {
            return;
        }
        try {
            cacheManager.getCache("user:member:status").evict(userId);
            log.info("用户 {} 的会员缓存已清除", userId);
        } catch (Exception e) {
            log.warn("清除会员缓存失败: userId={}", userId, e);
        }
    }

    private MemberDTO toDTO(Member member) {
        MemberDTO dto = new MemberDTO();
        BeanUtils.copyProperties(member, dto);
        return dto;
    }

    private Member toEntity(MemberDTO dto) {
        Member member = new Member();
        BeanUtils.copyProperties(dto, member);
        return member;
    }

    @Override
    @Cacheable(value = "user:member:status", key = "#userId")
    public Boolean isUserMember(Long userId) {
        if (userId == null) {
            return false;
        }
        return this.lambdaQuery()
                .eq(Member::getUserId, userId)
                .exists();
    }
}