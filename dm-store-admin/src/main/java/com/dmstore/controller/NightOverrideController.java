package com.dmstore.controller;

import com.dmstore.dto.request.NightOverrideSaveRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.NightOverrideListResponse;
import com.dmstore.dto.response.NightOverrideSaveResponse;
import com.dmstore.service.NightOverrideService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/scripts/{scriptId}/night-overrides")
@RequiredArgsConstructor
public class NightOverrideController {

    private final NightOverrideService nightOverrideService;

    @GetMapping
    public ApiResult<NightOverrideListResponse> list(@PathVariable Long scriptId,
                                                     @RequestParam String yearMonth) {
        return ApiResult.success(nightOverrideService.list(scriptId, yearMonth));
    }

    @PutMapping("/{openDate}")
    public ApiResult<NightOverrideSaveResponse> replace(
            @PathVariable Long scriptId,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate openDate,
            @Valid @RequestBody NightOverrideSaveRequest request) {
        return ApiResult.success(nightOverrideService.replace(scriptId, openDate, request));
    }
}
