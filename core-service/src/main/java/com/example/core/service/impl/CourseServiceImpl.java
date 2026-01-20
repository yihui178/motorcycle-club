// core-service/src/main/java/com/example/core/service/impl/CourseServiceImpl.java
package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exception.SpringException;
import com.example.common.result.HttpResult;
import com.example.core.dto.CourseDTO;
import com.example.core.entity.Activity;
import com.example.core.entity.Course;
import com.example.core.entity.Highlight;
import com.example.core.entity.Member;
import com.example.core.mapper.CourseMapper;
import com.example.core.service.ActivityService;
import com.example.core.service.CourseService;
import com.example.core.service.MemberService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 课程服务实现类
 * @author yihui
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseServiceImpl extends ServiceImpl<CourseMapper, Course> implements CourseService {

    private final CourseMapper courseMapper;
    private final MemberService memberService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ActivityService activityService;

    // 配置 ObjectMapper 支持 LocalDateTime
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Override
    public PageInfo<CourseDTO> pageCoursesWithDTO(int page, int pageSize, String keyword) {
        try {
            PageHelper.startPage(page, pageSize);
            List<Course> courseList = courseMapper.selectByKeyword(keyword);
            PageInfo<Course> coursePageInfo = new PageInfo<>(courseList);

            if (courseList.isEmpty()) {
                return createEmptyPageInfo(coursePageInfo);
            }

            List<Long> courseIds = courseList.stream()
                    .map(Course::getId)
                    .collect(Collectors.toList());
            Map<Long, List<Long>> courseHighlightMap = getHighlightsByCourseIds(courseIds);

            List<CourseDTO> dtoList = courseList.stream().map(course -> {
                CourseDTO dto = new CourseDTO();
                BeanUtils.copyProperties(course, dto);
                dto.setHighlightIds(
                        courseHighlightMap.getOrDefault(course.getId(), Collections.emptyList())
                );
                return dto;
            }).collect(Collectors.toList());

            PageInfo<CourseDTO> dtoPage = new PageInfo<>();
            dtoPage.setList(dtoList);
            dtoPage.setPageNum(coursePageInfo.getPageNum());
            dtoPage.setPageSize(coursePageInfo.getPageSize());
            dtoPage.setTotal(coursePageInfo.getTotal());
            dtoPage.setPages(coursePageInfo.getPages());
            return dtoPage;
        } catch (Exception e) {
            log.error("查询课程分页失败", e);
            throw new SpringException("查询课程分页失败: " + e.getMessage(), 500, e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> addCourse(CourseDTO dto) {
        Course course = convertToEntity(dto);

        boolean success = this.save(course);
        if (!success) {
            return HttpResult.error(500, "新增课程失败");
        }

        saveOrUpdateHighlights(course);

        // 自动创建对应的培训活动
        createTrainingActivity(course);

        // 通知所有会员新课程上线（通过 Kafka）
        notifyMembersAboutNewCourse(course);

        return HttpResult.ok("新增成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> updateCourse(CourseDTO dto) {
        if (dto.getId() == null) {
            return HttpResult.error(400, "课程ID不能为空");
        }

        Course existingCourse = this.getById(dto.getId());
        if (existingCourse == null) {
            return HttpResult.error(404, "课程不存在");
        }

        Course course = convertToEntity(dto);
        boolean success = this.updateById(course);

        if (!success) {
            return HttpResult.error(500, "更新课程失败");
        }

        saveOrUpdateHighlights(course);

        // 同步更新关联的培训活动
        updateTrainingActivity(course);

        return HttpResult.ok("更新成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> deleteCourse(Long courseId) {
        if (courseId == null) {
            return HttpResult.error(400, "课程ID不能为空");
        }

        Course existingCourse = this.getById(courseId);
        if (existingCourse == null) {
            return HttpResult.error(404, "课程不存在");
        }

        // 检查是否有关联的培训活动报名
        Activity relatedActivity = activityService.lambdaQuery()
                .eq(Activity::getCourseId, courseId)
                .one();

        if (relatedActivity != null && relatedActivity.getCurrentParticipants() > 0) {
            return HttpResult.error(400, "该课程已有学员报名，无法删除");
        }

        boolean success = this.removeById(courseId);
        if (!success) {
            return HttpResult.error(500, "删除课程失败");
        }

        // 删除关联的培训活动
        if (relatedActivity != null) {
            activityService.removeById(relatedActivity.getId());
            log.info("已删除关联的培训活动: activityId={}", relatedActivity.getId());
        }

        return HttpResult.ok("删除成功");
    }

    @Override
    public Map<Long, List<Long>> getHighlightsByCourseIds(List<Long> courseIds) {
        if (courseIds == null || courseIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Map<String, Object>> highlightMaps = courseMapper.selectHighlightsByCourseIds(courseIds);
        return highlightMaps.stream()
                .collect(Collectors.groupingBy(
                        m -> ((Number) m.get("course_id")).longValue(),
                        Collectors.mapping(
                                m -> ((Number) m.get("id")).longValue(),
                                Collectors.toList()
                        )
                ));
    }

    // ========== 私有辅助方法 ==========

    /**
     * 为课程创建对应的培训活动
     */
    private void createTrainingActivity(Course course) {
        try {
            Activity activity = new Activity();
            activity.setCourseId(course.getId());
            activity.setActivityName(course.getCourseName());
            activity.setActivityType("培训");
            activity.setDescription(course.getDescription());

            // 使用固定的未来时间，表示长期有效的培训课程
            activity.setStartTime(LocalDateTime.now().plusYears(10));

            activity.setLocation(course.getLocation() != null && !course.getLocation().isEmpty()
                    ? course.getLocation()
                    : "待定");
            activity.setMaxParticipants(course.getMaxStudents() != null ? course.getMaxStudents() : 0);
            activity.setCurrentParticipants(0);
            activity.setContactPerson(course.getInstructor() != null
                    ? course.getInstructor()
                    : "专业教练");
            activity.setContactPhone(course.getContactPhone());

            activityService.save(activity);
            log.info("为课程【{}】创建了对应的培训活动，活动ID: {}",
                    course.getCourseName(), activity.getId());
        } catch (Exception e) {
            log.error("创建培训活动失败", e);
            // 不影响课程创建，只记录日志
        }
    }

    /**
     * 更新课程时同步更新培训活动
     */
    private void updateTrainingActivity(Course course) {
        try {
            Activity activity = activityService.lambdaQuery()
                    .eq(Activity::getCourseId, course.getId())
                    .one();

            if (activity != null) {
                activity.setActivityName(course.getCourseName());
                activity.setDescription(course.getDescription());
                activity.setStartTime(LocalDateTime.now().plusYears(10));
                activity.setLocation(course.getLocation() != null && !course.getLocation().isEmpty()
                        ? course.getLocation()
                        : "待定");
                activity.setContactPerson(course.getInstructor() != null
                        ? course.getInstructor()
                        : "专业教练");
                activity.setMaxParticipants(course.getMaxStudents() != null ? course.getMaxStudents() : 0);
                activity.setContactPhone(course.getContactPhone());

                activityService.updateById(activity);
                log.info("同步更新了课程【{}】对应的培训活动", course.getCourseName());
            } else {
                // 如果活动不存在，则创建新活动
                createTrainingActivity(course);
            }
        } catch (Exception e) {
            log.error("更新培训活动失败", e);
        }
    }

    /**
     * 通知所有会员新课程上线
     */
    private void notifyMembersAboutNewCourse(Course course) {
        try {
            List<Long> memberUserIds = memberService.list().stream()
                    .map(Member::getUserId)
                    .toList();

            if (!memberUserIds.isEmpty()) {
                Map<String, Object> message = new HashMap<>();
                message.put("userIds", memberUserIds);
                message.put("title", "新课程上线通知");
                message.put("content", String.format(
                        "新课程【%s】已上线！%s，%s",
                        course.getCourseName(),
                        course.getCategory(),
                        course.getOnline() ? "线上授课" : "线下实操"
                ));
                message.put("type", "COURSE");
                message.put("isBatch", true);
//                message.put("createTime", LocalDateTime.now().toString());

                String json = objectMapper.writeValueAsString(message);
                kafkaTemplate.send("notification-topic", json);
                log.info("已通过 Kafka 通知 {} 位会员新课程上线", memberUserIds.size());
            }
        } catch (Exception e) {
            log.error("发送课程通知失败", e);
        }
    }

    /**
     * DTO 转 Entity
     */
    private Course convertToEntity(CourseDTO dto) {
        Course course = new Course();
        BeanUtils.copyProperties(dto, course);
        if (dto.getHighlightIds() != null && !dto.getHighlightIds().isEmpty()) {
            List<Highlight> highlights = dto.getHighlightIds().stream()
                    .map(id -> {
                        Highlight h = new Highlight();
                        h.setId(id);
                        return h;
                    })
                    .collect(Collectors.toList());
            course.setHighlights(highlights);
        }
        return course;
    }

    /**
     * 保存或更新课程亮点关联
     */
    private void saveOrUpdateHighlights(Course course) {
        Long courseId = course.getId();
        int deletedRows = courseMapper.deleteHighlightsByCourseId(courseId);
        log.info("删除关联: courseId={}, deletedRows={}", courseId, deletedRows);

        if (course.getHighlights() != null && !course.getHighlights().isEmpty()) {
            int successCount = 0;
            for (Highlight highlight : course.getHighlights()) {
                int inserted = courseMapper.insertCourseHighlight(courseId, highlight.getId());
                if (inserted > 0) {
                    successCount++;
                }
            }
            log.info("新增关联: courseId={}, successCount={}", courseId, successCount);
        }
    }

    /**
     * 创建空分页结果
     */
    private PageInfo<CourseDTO> createEmptyPageInfo(PageInfo<Course> coursePageInfo) {
        PageInfo<CourseDTO> emptyPage = new PageInfo<>();
        emptyPage.setList(Collections.emptyList());
        emptyPage.setPageNum(coursePageInfo.getPageNum());
        emptyPage.setPageSize(coursePageInfo.getPageSize());
        emptyPage.setTotal(coursePageInfo.getTotal());
        emptyPage.setPages(coursePageInfo.getPages());
        return emptyPage;
    }
}