// core-service/src/main/java/com/example/core/service/impl/NewsServiceImpl.java
package com.example.core.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.result.HttpResult;
import com.example.core.dto.NewsDTO;
import com.example.core.entity.News;
import com.example.core.entity.User;
import com.example.core.mapper.NewsMapper;
import com.example.core.mq.NotificationUtil;
import com.example.core.service.NewsService;
import com.example.core.service.UserService;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class NewsServiceImpl extends ServiceImpl<NewsMapper, News> implements NewsService {

    private final NewsMapper newsMapper;
    private final NotificationUtil notificationUtil;
    private final UserService userService;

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
        // ✅ 不需要手动校验，Controller 的 @Valid 已经自动校验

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

        // 如果是会员发布，通知所有管理员
        if (!isAdmin) {
            notificationUtil.notifyAllAdmins(
                    "新动态待审核",
                    String.format("%s 发布了新动态【%s】，请及时审核",
                            news.getCreatorName(),
                            news.getNewsName()),
                    "NEWS"
            );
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

        // 发送审核结果通知给创建者
        if (news.getCreatorId() != null) {
            notificationUtil.send(
                    news.getCreatorId(),
                    "approve".equals(action) ? "动态审核通过" : "动态审核未通过",
                    String.format("您发布的动态【%s】%s",
                            news.getNewsName(),
                            "approve".equals(action) ? "已通过审核并发布" : "未通过审核，请修改后重新提交"),
                    "NEWS"
            );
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