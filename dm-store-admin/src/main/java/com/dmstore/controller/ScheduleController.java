package com.dmstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.ScheduleResponse;
import com.dmstore.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    /** 创建排班 */
    @PostMapping
    public ApiResult<ScheduleResponse> create(@Valid @RequestBody ScheduleCreateRequest request) {
        return ApiResult.success(scheduleService.create(request));
    }

    /** 更新排班 */
    @PutMapping("/{id}")
    public ApiResult<ScheduleResponse> update(@PathVariable("id") Long scheduleId,
                                               @Valid @RequestBody ScheduleCreateRequest request) {
        return ApiResult.success(scheduleService.update(scheduleId, request));
    }

    /** 删除排班 */
    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable("id") Long scheduleId) {
        scheduleService.delete(scheduleId);
        return ApiResult.success();
    }

    /** 分页查询排班列表 */
    @GetMapping
    public ApiResult<Page<ScheduleResponse>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        return ApiResult.success(scheduleService.list(page, size, startDate, endDate));
    }

    /** 查询排班详情 */
    @GetMapping("/{id}")
    public ApiResult<ScheduleResponse> getById(@PathVariable("id") Long scheduleId) {
        return ApiResult.success(scheduleService.getById(scheduleId));
    }

    /** 按月查询排班日历 */
    @GetMapping("/calendar")
    public ApiResult<List<ScheduleResponse>> calendar(@RequestParam int year,
                                                       @RequestParam int month) {
        return ApiResult.success(scheduleService.calendar(year, month));
    }

    /** 查询剧本每个主角角色在当前时段可用的DM列表 */
    @GetMapping("/characters/available-dms")
    public ApiResult<List<CharacterAvailableDmsResponse>> getAvailableDms(
            @RequestParam Long scriptId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate scheduleDate,
            @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
            @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime endTime,
            @RequestParam(required = false) Long excludeScheduleId) {
        return ApiResult.success(scheduleService.getAvailableDms(
                scriptId, scheduleDate, startTime, endTime, excludeScheduleId));
    }
}
