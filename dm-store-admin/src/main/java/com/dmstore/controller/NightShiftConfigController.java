package com.dmstore.controller;

import com.dmstore.dto.request.NightShiftConfigSaveRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.NightShiftConfigResponse;
import com.dmstore.service.NightShiftConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/scripts/{scriptId}/night-shift-config")
@RequiredArgsConstructor
public class NightShiftConfigController {

    private final NightShiftConfigService nightShiftConfigService;

    @GetMapping
    public ApiResult<NightShiftConfigResponse> get(@PathVariable Long scriptId) {
        return ApiResult.success(nightShiftConfigService.getByScript(scriptId));
    }

    @PutMapping
    public ApiResult<NightShiftConfigResponse> save(@PathVariable Long scriptId,
                                                    @Valid @RequestBody NightShiftConfigSaveRequest request) {
        return ApiResult.success(nightShiftConfigService.save(scriptId, request));
    }
}
