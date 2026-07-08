package com.dmstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ShiftCreateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.ShiftResponse;
import com.dmstore.service.ShiftService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/shifts")
@RequiredArgsConstructor
public class ShiftController {

    private final ShiftService shiftService;

    /** 创建值班 */
    @PostMapping
    public ApiResult<ShiftResponse> create(@Valid @RequestBody ShiftCreateRequest request) {
        return ApiResult.success(shiftService.create(request));
    }

    /** 更新值班 */
    @PutMapping("/{id}")
    public ApiResult<ShiftResponse> update(@PathVariable("id") Long shiftId,
                                            @Valid @RequestBody ShiftCreateRequest request) {
        return ApiResult.success(shiftService.update(shiftId, request));
    }

    /** 查询值班详情 */
    @GetMapping("/{id}")
    public ApiResult<ShiftResponse> getById(@PathVariable("id") Long shiftId) {
        return ApiResult.success(shiftService.getById(shiftId));
    }

    /** 分页查询值班列表 */
    @GetMapping
    public ApiResult<Page<ShiftResponse>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) Long dmId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return ApiResult.success(shiftService.list(page, size, dmId, startDate, endDate));
    }

    /** 签到 */
    @PutMapping("/{id}/check-in")
    public ApiResult<Void> checkIn(@PathVariable("id") Long shiftId) {
        shiftService.checkIn(shiftId);
        return ApiResult.success();
    }

    /** 签退 */
    @PutMapping("/{id}/check-out")
    public ApiResult<Void> checkOut(@PathVariable("id") Long shiftId) {
        shiftService.checkOut(shiftId);
        return ApiResult.success();
    }
}
