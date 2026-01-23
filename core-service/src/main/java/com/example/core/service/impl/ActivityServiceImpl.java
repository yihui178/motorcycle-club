package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exception.SpringException;
import com.example.common.result.HttpResult;
import com.example.core.dto.ActivityDTO;
import com.example.core.entity.Activity;
import com.example.core.mapper.ActivityMapper;
import com.example.core.mq.NotificationUtil;
import com.example.core.service.ActivityService;
import com.example.core.service.MemberService;  // ✅ 添加
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 活动服务实现类
 * @author yihui
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl extends ServiceImpl<ActivityMapper, Activity>
        implements ActivityService {

    private final ActivityMapper activityMapper;
    private final NotificationUtil notificationUtil;
    private final MemberService memberService;

    // ========== 查询操作 ==========

    @Override
    public PageInfo<ActivityDTO> pageActivitiesWithDTO(int page, int pageSize, String keyword) {
        try {
            PageHelper.startPage(page, pageSize);
            List<Activity> activityList = activityMapper.selectByKeyword(keyword);
            PageInfo<Activity> activityPageInfo = new PageInfo<>(activityList);

            if (activityList.isEmpty()) {
                return createEmptyPageInfo(activityPageInfo);
            }

            return convertToPageInfo(activityPageInfo);
        } catch (Exception e) {
            log.error("查询活动分页失败", e);
            throw new SpringException("查询活动分页失败: " + e.getMessage(), 500, e);
        }
    }

    // ========== CUD 操作 ==========

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> addActivity(ActivityDTO dto) {
        Activity activity = convertToEntity(dto);
        activity.setCurrentParticipants(0);

        boolean success = this.save(activity);
        if (!success) {
            return HttpResult.error(500, "新增活动失败");
        }

        // ✅ 先获取所有会员的用户ID
        List<Long> memberUserIds = memberService.getAllMemberUserIds();

        // ✅ 批量通知所有会员（传入会员用户ID列表）
        notificationUtil.notifyAllMembers(
                memberUserIds,  // ✅ 添加这个参数
                "新活动发布通知",
                String.format("新活动【%s】已发布！活动类型：%s，开始时间：%s，地点：%s",
                        activity.getActivityName(),
                        activity.getActivityType(),
                        activity.getStartTime(),
                        activity.getLocation()),
                "ACTIVITY"
        );

        log.info("✅ 新活动已发布并通知 {} 位会员: {}", memberUserIds.size(), activity.getActivityName());
        return HttpResult.ok("新增成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> updateActivity(ActivityDTO dto) {
        if (dto.getId() == null) {
            return HttpResult.error(400, "活动ID不能为空");
        }

        Activity existingActivity = this.getById(dto.getId());
        if (existingActivity == null) {
            return HttpResult.error(404, "活动不存在");
        }

        Activity activity = convertToEntity(dto);
        // 保留当前报名人数
        activity.setCurrentParticipants(existingActivity.getCurrentParticipants());

        boolean success = this.updateById(activity);
        if (!success) {
            return HttpResult.error(500, "更新活动失败");
        }

        log.info("✅ 活动信息已更新: {}", activity.getActivityName());
        return HttpResult.ok("更新成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> deleteActivity(Long activityId) {
        if (activityId == null) {
            return HttpResult.error(400, "活动ID不能为空");
        }

        Activity existingActivity = this.getById(activityId);
        if (existingActivity == null) {
            return HttpResult.error(404, "活动不存在");
        }

        // 检查是否有报名记录
        if (existingActivity.getCurrentParticipants() > 0) {
            return HttpResult.error(400, "该活动已有人报名，无法删除");
        }

        boolean success = this.removeById(activityId);
        if (!success) {
            return HttpResult.error(500, "删除活动失败");
        }

        log.info("✅ 活动已删除: {}", existingActivity.getActivityName());
        return HttpResult.ok("删除成功");
    }

    // ========== 私有辅助方法 ==========

    /**
     * 创建空分页结果
     */
    private PageInfo<ActivityDTO> createEmptyPageInfo(PageInfo<Activity> activityPageInfo) {
        PageInfo<ActivityDTO> emptyPage = new PageInfo<>();
        emptyPage.setList(Collections.emptyList());
        emptyPage.setPageNum(activityPageInfo.getPageNum());
        emptyPage.setPageSize(activityPageInfo.getPageSize());
        emptyPage.setTotal(activityPageInfo.getTotal());
        emptyPage.setPages(activityPageInfo.getPages());
        return emptyPage;
    }

    /**
     * 转换分页数据
     */
    private PageInfo<ActivityDTO> convertToPageInfo(PageInfo<Activity> activityPageInfo) {
        List<ActivityDTO> dtoList = activityPageInfo.getList().stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());

        PageInfo<ActivityDTO> dtoPage = new PageInfo<>();
        dtoPage.setList(dtoList);
        dtoPage.setPageNum(activityPageInfo.getPageNum());
        dtoPage.setPageSize(activityPageInfo.getPageSize());
        dtoPage.setTotal(activityPageInfo.getTotal());
        dtoPage.setPages(activityPageInfo.getPages());
        return dtoPage;
    }

    /**
     * Entity 转 DTO
     */
    private ActivityDTO convertToDTO(Activity activity) {
        ActivityDTO dto = new ActivityDTO();
        BeanUtils.copyProperties(activity, dto);
        return dto;
    }

    /**
     * DTO 转 Entity
     */
    private Activity convertToEntity(ActivityDTO dto) {
        Activity activity = new Activity();
        BeanUtils.copyProperties(dto, activity);
        return activity;
    }
}