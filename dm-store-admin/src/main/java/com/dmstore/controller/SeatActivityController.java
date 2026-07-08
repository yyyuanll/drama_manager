package com.dmstore.controller;

import com.dmstore.dto.request.SeatActivityCreateRequest;
import com.dmstore.dto.request.SeatGrantRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.SeatActivityResponse;
import com.dmstore.dto.response.SeatGrantRecordResponse;
import com.dmstore.entity.SeatLockRecord;
import com.dmstore.service.SeatActivityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/seat-activities")
@RequiredArgsConstructor
public class SeatActivityController {

    private final SeatActivityService seatActivityService;

    @PostMapping
    public ApiResult<SeatActivityResponse> create(@Valid @RequestBody SeatActivityCreateRequest request) {
        return ApiResult.success(seatActivityService.create(request));
    }

    @GetMapping
    public ApiResult<PageResult<SeatActivityResponse>> list(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer activityType,
            @RequestParam(required = false) Integer status) {
        return ApiResult.success(seatActivityService.queryPage(page, size, keyword, activityType, status));
    }

    @GetMapping("/{id}")
    public ApiResult<SeatActivityResponse> detail(@PathVariable("id") Long activityId) {
        return ApiResult.success(seatActivityService.getDetail(activityId));
    }

    @PutMapping("/{id}")
    public ApiResult<SeatActivityResponse> update(@PathVariable("id") Long activityId, @Valid @RequestBody SeatActivityCreateRequest request) {
        return ApiResult.success(seatActivityService.update(activityId, request));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable("id") Long activityId) {
        seatActivityService.delete(activityId);
        return ApiResult.success();
    }

    @PostMapping("/{id}/publish")
    public ApiResult<Void> publish(@PathVariable("id") Long activityId) {
        seatActivityService.publish(activityId);
        return ApiResult.success();
    }

    @PostMapping("/{id}/cancel")
    public ApiResult<Void> cancel(@PathVariable("id") Long activityId) {
        seatActivityService.cancel(activityId);
        return ApiResult.success();
    }

    @PostMapping("/{id}/grant")
    public ApiResult<Void> grant(@PathVariable("id") Long activityId, @Valid @RequestBody SeatGrantRequest request) {
        seatActivityService.grant(activityId, request);
        return ApiResult.success();
    }

    @GetMapping("/records")
    public ApiResult<PageResult<SeatGrantRecordResponse>> grantRecords(
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "20") Integer size,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Long activityId) {
        return ApiResult.success(seatActivityService.queryGrantRecords(page, size, memberId, activityId));
    }

    @GetMapping("/records/{id}")
    public ApiResult<SeatGrantRecordResponse> grantRecordDetail(@PathVariable("id") Long grantId) {
        return ApiResult.success(seatActivityService.getGrantRecordDetail(grantId));
    }

    @PostMapping("/locks")
    public ApiResult<SeatLockRecord> lockSeats(
            @RequestParam Long memberId,
            @RequestParam Long scheduleId,
            @RequestParam Integer lockType,
            @RequestParam Integer lockCount,
            @RequestParam(required = false) String remark) {
        return ApiResult.success(seatActivityService.lockSeats(memberId, scheduleId, lockType, lockCount, remark));
    }

    @PostMapping("/locks/{id}/release")
    public ApiResult<Void> releaseLock(@PathVariable("id") Long lockId) {
        seatActivityService.releaseLock(lockId);
        return ApiResult.success();
    }
}
