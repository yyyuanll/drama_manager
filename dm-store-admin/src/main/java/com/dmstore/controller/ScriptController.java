package com.dmstore.controller;

import com.dmstore.dto.request.ScriptCreateRequest;
import com.dmstore.dto.request.ScriptQueryRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.ScriptDetailResponse;
import com.dmstore.dto.response.ScriptResponse;
import com.dmstore.service.ScriptService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/scripts")
@RequiredArgsConstructor
public class ScriptController {

    private final ScriptService scriptService;

    @PostMapping
    public ApiResult<ScriptDetailResponse> create(@Valid @RequestBody ScriptCreateRequest request) {
        return ApiResult.success(scriptService.create(request));
    }

    @GetMapping
    public ApiResult<PageResult<ScriptResponse>> list(@Valid ScriptQueryRequest request) {
        return ApiResult.success(scriptService.list(request));
    }

    @GetMapping("/{id}")
    public ApiResult<ScriptDetailResponse> detail(@PathVariable Long id) {
        return ApiResult.success(scriptService.getById(id));
    }

    @PutMapping("/{id}")
    public ApiResult<ScriptDetailResponse> update(@PathVariable Long id, @Valid @RequestBody ScriptCreateRequest request) {
        return ApiResult.success(scriptService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        scriptService.delete(id);
        return ApiResult.success();
    }

    @PutMapping("/{id}/disable")
    public ApiResult<Void> disable(@PathVariable Long id) {
        scriptService.disable(id);
        return ApiResult.success();
    }

    @PutMapping("/{id}/enable")
    public ApiResult<Void> enable(@PathVariable Long id) {
        scriptService.enable(id);
        return ApiResult.success();
    }
}
