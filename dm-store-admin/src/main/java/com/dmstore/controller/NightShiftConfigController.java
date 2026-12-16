package com.dmstore.controller;

import com.dmstore.dto.request.NightShiftConfigSaveRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.NightConfigResponse;
import com.dmstore.service.NightShiftConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/scripts/{scriptId}/night-shift-config")
@RequiredArgsConstructor
public class NightShiftConfigController {

    private final NightShiftConfigService nightShiftConfigService;

    @GetMapping
    public ApiResult<NightConfigResponse> get(@PathVariable Long scriptId) {
        return ApiResult.success(nightShiftConfigService.getByScript(scriptId));
    }

    @PutMapping
    public ApiResult<NightConfigResponse> save(@PathVariable Long scriptId,
                                               @Valid @RequestBody NightShiftConfigSaveRequest request) {
        return ApiResult.success(nightShiftConfigService.save(scriptId, request));
    }
}
