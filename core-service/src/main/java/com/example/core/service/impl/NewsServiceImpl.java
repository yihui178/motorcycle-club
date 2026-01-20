// core-service/src/main/java/com/example/core/service/impl/NewsServiceImpl.java
package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.result.HttpResult;
import com.example.core.dto.NewsDTO;
import com.example.core.entity.News;
import com.example.core.entity.Role;
import com.example.core.entity.User;
import com.example.core.entity.UserRole;
import com.example.core.mapper.NewsMapper;
import com.example.core.service.NewsService;
import com.example.core.service.RoleService;
import com.example.core.service.UserRoleService;
import com.example.core.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 新闻服务实现类
 * @author yihui
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewsServiceImpl extends ServiceImpl<NewsMapper, News> implements NewsService {

    private final NewsMapper newsMapper;
    private final UserService userService;
    private final RoleService roleService;
    private final UserRoleService userRoleService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public PageInfo<NewsDTO> pageNewsWithDTO(int page, int pageSize, String keyword, String category) {
        try {
            try (Page<Object> ignored = PageHelper.startPage(page, pageSize)) {
                List<News> newsList = newsMapper.selectByKeywordAndCategory(keyword, category);
                PageInfo<News> newsPageInfo = new PageInfo<>(newsList);
                if (newsList.isEmpty()) {
                    return createEmptyPageInfo(newsPageInfo);
                }
                return convertToPageInfo(newsPageInfo);
            }
        } catch (Exception e) {
            log.error("查询新闻分页失败", e);
            throw new RuntimeException("查询新闻分页失败: " + e.getMessage(), e);
        }
    }

    @Override
    public PageInfo<NewsDTO> pageNewsForAdmin(int page, int pageSize, String keyword, String category, String status) {
        try {
            try (Page<Object> ignored = PageHelper.startPage(page, pageSize)) {
                List<News> newsList = newsMapper.selectAllForAdmin(keyword, category, status);
                PageInfo<News> newsPageInfo = new PageInfo<>(newsList);
                if (newsList.isEmpty()) {
                    return createEmptyPageInfo(newsPageInfo);
                }
                return convertToPageInfo(newsPageInfo);
            }
        } catch (Exception e) {
            log.error("查询新闻分页失败", e);
            throw new RuntimeException("查询新闻分页失败: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> addNews(NewsDTO dto, Long userId, boolean isAdmin) {
        validateNewsDTO(dto);

        News news = convertToEntity(dto);

        // 获取用户信息
        try {
            User user = userService.getById(userId);
            if (user != null) {
                news.setCreatorName(user.getName());
            } else {
                news.setCreatorName("未知用户");
            }
        } catch (Exception e) {
            log.error("获取用户信息失败: userId={}", userId, e);
            news.setCreatorName("未知用户");
        }

        news.setCreatorId(userId);
        news.setStatus(isAdmin ? "approved" : "pending");
        news.setDeleted(false);

        this.save(news);

        // ✅ 如果是会员发布，通知所有管理员（通过 Kafka）
        if (!isAdmin) {
            try {
                List<Long> adminUserIds = getAllAdminUserIds();

                if (!adminUserIds.isEmpty()) {
                    Map<String, Object> message = new HashMap<>();
                    message.put("userIds", adminUserIds);
                    message.put("title", "新动态待审核");
                    message.put("content", String.format(
                            "%s 发布了新动态【%s】，请及时审核",
                            news.getCreatorName(),
                            news.getNewsName()
                    ));
                    message.put("type", "NEWS");
                    message.put("isBatch", true);

                    String json = objectMapper.writeValueAsString(message);
                    kafkaTemplate.send("notification-topic", json);
                    log.info("✅ 已通知 {} 位管理员审核新动态", adminUserIds.size());
                }
            } catch (Exception e) {
                log.error("❌ 通知管理员失败", e);
            }
        }

        return HttpResult.ok(isAdmin ? "发布成功" : "提交成功，请等待审核");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> reviewNews(Long newsId, String action) {
        News news = this.getById(newsId);
        if (news == null || Boolean.TRUE.equals(news.getDeleted())) {
            return HttpResult.error(404, "动态不存在");
        }
        if (!"pending".equals(news.getStatus())) {
            return HttpResult.error(400, "该动态已审核");
        }

        news.setStatus("approve".equals(action) ? "approved" : "rejected");
        this.updateById(news);

        // ✅ 发送审核结果通知给创建者（通过 Kafka）
        if (news.getCreatorId() != null) {
            try {
                Map<String, Object> message = new HashMap<>();
                message.put("userId", news.getCreatorId());
                message.put("title", "approve".equals(action) ? "动态审核通过" : "动态审核未通过");
                message.put("content", String.format(
                        "您发布的动态【%s】%s",
                        news.getNewsName(),
                        "approve".equals(action)
                                ? "已通过审核并发布"
                                : "未通过审核，请修改后重新提交"
                ));
                message.put("type", "NEWS");
                message.put("isBatch", false);

                String json = objectMapper.writeValueAsString(message);
                kafkaTemplate.send("notification-topic", json);
                log.info("✅ 已发送审核通知到 Kafka: newsId={}", newsId);
            } catch (Exception e) {
                log.error("❌ 发送审核通知失败", e);
            }
        }

        return HttpResult.ok("审核成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> updateNews(NewsDTO dto) {
        if (dto.getId() == null) {
            return HttpResult.error(400, "新闻ID不能为空");
        }

        News existingNews = this.getById(dto.getId());
        if (existingNews == null || Boolean.TRUE.equals(existingNews.getDeleted())) {
            return HttpResult.error(404, "新闻不存在");
        }

        validateNewsDTO(dto);

        News news = convertToEntity(dto);
        news.setDeleted(existingNews.getDeleted());

        this.updateById(news);

        return HttpResult.ok("更新成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HttpResult<String> deleteNews(Long newsId) {
        if (newsId == null) {
            return HttpResult.error(400, "新闻ID不能为空");
        }

        News existingNews = this.getById(newsId);
        if (existingNews == null || Boolean.TRUE.equals(existingNews.getDeleted())) {
            return HttpResult.error(404, "新闻不存在");
        }

        existingNews.setDeleted(true);
        this.updateById(existingNews);

        return HttpResult.ok("删除成功");
    }

    // ========== 私有辅助方法 ==========

    /**
     * 获取所有管理员的用户ID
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

    /**
     * 创建空分页结果
     */
    private PageInfo<NewsDTO> createEmptyPageInfo(PageInfo<News> newsPageInfo) {
        PageInfo<NewsDTO> emptyPage = new PageInfo<>();
        emptyPage.setList(Collections.emptyList());
        emptyPage.setPageNum(newsPageInfo.getPageNum());
        emptyPage.setPageSize(newsPageInfo.getPageSize());
        emptyPage.setTotal(newsPageInfo.getTotal());
        emptyPage.setPages(newsPageInfo.getPages());
        return emptyPage;
    }

    /**
     * 转换分页数据
     */
    private PageInfo<NewsDTO> convertToPageInfo(PageInfo<News> newsPageInfo) {
        List<NewsDTO> dtoList = newsPageInfo.getList().stream()
                .map(this::convertToDTO)
                .toList();

        PageInfo<NewsDTO> dtoPage = new PageInfo<>();
        dtoPage.setList(dtoList);
        dtoPage.setPageNum(newsPageInfo.getPageNum());
        dtoPage.setPageSize(newsPageInfo.getPageSize());
        dtoPage.setTotal(newsPageInfo.getTotal());
        dtoPage.setPages(newsPageInfo.getPages());
        return dtoPage;
    }

    /**
     * 参数校验
     */
    private void validateNewsDTO(NewsDTO dto) {
        if (dto.getNewsName() == null || dto.getNewsName().trim().isEmpty()) {
            throw new RuntimeException("新闻名称不能为空");
        }
        if (dto.getNewsName().length() > 20) {
            throw new RuntimeException("新闻名称不能超过20个字");
        }
        if (dto.getNewsContent() == null || dto.getNewsContent().trim().isEmpty()) {
            throw new RuntimeException("新闻内容不能为空");
        }
        if (dto.getNewsContent().length() > 200) {
            throw new RuntimeException("新闻内容不能超过200个字");
        }
        if (dto.getNewsCategory() == null || dto.getNewsCategory().isEmpty()) {
            throw new RuntimeException("新闻分类不能为空");
        }
        if (dto.getNewsDescription() == null || dto.getNewsDescription().trim().isEmpty()) {
            throw new RuntimeException("新闻简介不能为空");
        }
        if (dto.getHasImage() == null) {
            throw new RuntimeException("是否有配图不能为空");
        }
        if (dto.getNewsTags() == null || dto.getNewsTags().isEmpty()) {
            throw new RuntimeException("新闻标签不能为空");
        }
    }
    /**
     * Entity 转 DTO
     */
    private NewsDTO convertToDTO(News news) {
        NewsDTO dto = new NewsDTO();
        BeanUtils.copyProperties(news, dto);
        if (news.getNewsCategory() != null && !news.getNewsCategory().isEmpty()) {
            dto.setNewsCategory(Arrays.asList(news.getNewsCategory().split(",")));
        } else {
            dto.setNewsCategory(Collections.emptyList());
        }
        if (news.getNewsTags() != null && !news.getNewsTags().isEmpty()) {
            dto.setNewsTags(Arrays.asList(news.getNewsTags().split(",")));
        } else {
            dto.setNewsTags(Collections.emptyList());
        }
        return dto;
    }
    /**
     * DTO 转 Entity
     */
    private News convertToEntity(NewsDTO dto) {
        News news = new News();
        BeanUtils.copyProperties(dto, news);
        if (dto.getNewsCategory() != null && !dto.getNewsCategory().isEmpty()) {
            news.setNewsCategory(String.join(",", dto.getNewsCategory()));
        }
        if (dto.getNewsTags() != null && !dto.getNewsTags().isEmpty()) {
            news.setNewsTags(String.join(",", dto.getNewsTags()));
        }
        if (Boolean.FALSE.equals(dto.getHasImage())) {
            news.setImageUrl("");
        }
        return news;
    }
}