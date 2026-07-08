package com.dmstore.controller;

import com.dmstore.dto.request.NightShiftOverrideRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.entity.NightShiftOverride;
import com.dmstore.service.NightShiftOverrideService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/night-shift-overrides")
@RequiredArgsConstructor
public class NightShiftOverrideController {

    private final NightShiftOverrideService nightShiftOverrideService;

    @GetMapping
    public ApiResult<List<NightShiftOverride>> list(@RequestParam String yearMonth) {
        return ApiResult.success(nightShiftOverrideService.listByStoreIdAndMonth(yearMonth));
    }

    @PostMapping
    public ApiResult<NightShiftOverride> create(@Valid @RequestBody NightShiftOverrideRequest request) {
        return ApiResult.success(nightShiftOverrideService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResult<NightShiftOverride> update(@PathVariable Long id, @Valid @RequestBody NightShiftOverrideRequest request) {
        return ApiResult.success(nightShiftOverrideService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable Long id) {
        nightShiftOverrideService.delete(id);
        return ApiResult.success();
    }
}
