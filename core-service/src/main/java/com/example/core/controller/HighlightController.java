package com.example.core.controller;

import com.example.common.result.HttpResult;
import com.example.core.dto.HighlightDTO;
import com.example.core.service.HighlightService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
/**
 * 亮点管理控制器（精简版）
 * @author yihui
 */
@RestController
@RequestMapping("/highlight")
@RequiredArgsConstructor
@Tag(name = "亮点管理", description = "亮点的增删改查接口")
public class HighlightController {

    private final HighlightService highlightService;

    @GetMapping("/list")
    @Operation(summary = "查询所有亮点")
    public HttpResult<List<HighlightDTO>> list() {
        return HttpResult.ok(highlightService.listAllHighlights());
    }
    @PostMapping("/add")
    @Operation(summary = "新增亮点")
    public HttpResult<String> add(@Valid @RequestBody HighlightDTO dto) {
        return highlightService.addHighlight(dto);
    }
    @PutMapping("/update")
    @Operation(summary = "更新亮点")
    public HttpResult<String> update(@Valid @RequestBody HighlightDTO dto) {
        return highlightService.updateHighlight(dto);
    }
    @PostMapping("/delete")
    @Operation(summary = "删除亮点")
    public HttpResult<String> delete(@RequestBody HighlightDTO dto) {
        return highlightService.deleteHighlight(dto.getId());
    }
}