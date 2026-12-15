package com.dmstore.controller;

import com.dmstore.dto.request.NightShiftOverrideRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.NightShiftOverrideListResponse;
import com.dmstore.dto.response.NightShiftOverrideResponse;
import com.dmstore.dto.response.RowVersionResponse;
import com.dmstore.service.NightShiftOverrideService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/scripts/{scriptId}/night-shift-overrides")
@RequiredArgsConstructor
public class NightShiftOverrideController {

    private final NightShiftOverrideService nightShiftOverrideService;

    @GetMapping
    public ApiResult<NightShiftOverrideListResponse> list(@PathVariable Long scriptId,
                                                          @RequestParam String yearMonth) {
        return ApiResult.success(nightShiftOverrideService.listByScriptAndMonth(scriptId, yearMonth));
    }

    @PostMapping
    public ApiResult<NightShiftOverrideResponse> create(@PathVariable Long scriptId,
                                                        @Valid @RequestBody NightShiftOverrideRequest request) {
        return ApiResult.success(nightShiftOverrideService.create(scriptId, request));
    }

    @PutMapping("/{overrideId}")
    public ApiResult<NightShiftOverrideResponse> update(@PathVariable Long scriptId,
                                                        @PathVariable Long overrideId,
                                                        @Valid @RequestBody NightShiftOverrideRequest request) {
        return ApiResult.success(nightShiftOverrideService.update(scriptId, overrideId, request));
    }

    @DeleteMapping("/{overrideId}")
    public ApiResult<RowVersionResponse> delete(@PathVariable Long scriptId,
                                                @PathVariable Long overrideId,
                                                @RequestParam Integer rowVersion) {
        Integer version = nightShiftOverrideService.delete(scriptId, overrideId, rowVersion);
        return ApiResult.success(new RowVersionResponse(version));
    }
}
