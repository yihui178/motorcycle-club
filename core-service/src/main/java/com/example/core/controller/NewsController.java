// core-service/src/main/java/com/example/core/controller/NewsController.java
package com.example.core.controller;

import com.example.common.result.HttpResult;
import com.example.common.utils.RequestUtils;
import com.example.core.dto.NewsDTO;
import com.example.core.service.NewsService;
import com.github.pagehelper.PageInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/news")
@RequiredArgsConstructor
@Tag(name = "新闻管理", description = "新闻的增删改查与分页接口")
public class NewsController {

    private final NewsService newsService;

    @GetMapping("/page")
    @Operation(summary = "分页查询新闻")
    public HttpResult<PageInfo<NewsDTO>> page(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "6") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        return HttpResult.ok(newsService.pageNewsWithDTO(page, pageSize, keyword, category));
    }

    @GetMapping("/page-admin")
    @Operation(summary = "管理员分页查询")
    public HttpResult<PageInfo<NewsDTO>> pageAdmin(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "6") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status) {
        return HttpResult.ok(newsService.pageNewsForAdmin(page, pageSize, keyword, category, status));
    }

    @PostMapping("/add")
    @Operation(summary = "新增新闻")
    public HttpResult<String> add(@Valid @RequestBody NewsDTO dto, HttpServletRequest request) {
        Long userId = RequestUtils.getCurrentUserId(request);
        boolean isAdmin = false;
        return newsService.addNews(dto, userId, isAdmin);
    }

    @PutMapping("/update")
    @Operation(summary = "更新新闻")
    public HttpResult<String> update(@Valid @RequestBody NewsDTO dto) {
        return newsService.updateNews(dto);
    }

    @PostMapping("/delete")
    @Operation(summary = "删除新闻")
    public HttpResult<String> delete(@RequestBody NewsDTO dto) {
        return newsService.deleteNews(dto.getId());
    }

    @PostMapping("/review")
    @Operation(summary = "审核动态")
    public HttpResult<String> review(@RequestBody Map<String, Object> data) {
        Long newsId = Long.valueOf(data.get("newsId").toString());
        String action = data.get("action").toString();
        return newsService.reviewNews(newsId, action);
    }
}