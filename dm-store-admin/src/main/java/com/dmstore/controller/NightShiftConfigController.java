package com.dmstore.controller;

import com.dmstore.dto.request.NightShiftConfigRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.NightShiftConfigResponse;
import com.dmstore.service.NightShiftConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/night-shift-configs")
@RequiredArgsConstructor
public class NightShiftConfigController {

    private final NightShiftConfigService nightShiftConfigService;

    @GetMapping
    public ApiResult<NightShiftConfigResponse> getByStoreId() {
        return ApiResult.success(nightShiftConfigService.getByStoreId());
    }

    @PutMapping
    public ApiResult<NightShiftConfigResponse> saveOrUpdate(@Valid @RequestBody NightShiftConfigRequest request) {
        return ApiResult.success(nightShiftConfigService.saveOrUpdate(request));
    }
}
