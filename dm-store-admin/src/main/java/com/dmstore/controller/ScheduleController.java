package com.dmstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ActualEndRequest;
import com.dmstore.dto.request.NightPreviewRequest;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.CalendarLeaveDayResponse;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.NightSummaryResponse;
import com.dmstore.dto.response.ScheduleResponse;
import com.dmstore.service.LeaveRecordService;
import com.dmstore.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;
    private final LeaveRecordService leaveRecordService;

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

    /** 取消排班（状态置 5） */
    @PutMapping("/{id}/cancel")
    public ApiResult<Void> cancel(@PathVariable("id") Long scheduleId) {
        scheduleService.cancel(scheduleId);
        return ApiResult.success();
    }

    /** 分页查询排班列表（可按 DM 过滤，按排班分页不重复） */
    @GetMapping
    public ApiResult<Page<ScheduleResponse>> list(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer size,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam(required = false) Long dmId) {
        return ApiResult.success(scheduleService.list(page, size, startDate, endDate, dmId));
    }

    /** 查询排班详情 */
    @GetMapping("/{id}")
    public ApiResult<ScheduleResponse> getById(@PathVariable("id") Long scheduleId) {
        return ApiResult.success(scheduleService.getById(scheduleId));
    }

    /** 按月查询排班日历（与展示月有交集的场次） */
    @GetMapping("/calendar")
    public ApiResult<List<ScheduleResponse>> calendar(@RequestParam int year,
                                                       @RequestParam int month) {
        return ApiResult.success(scheduleService.calendar(year, month));
    }

    /** 按月查询排班日历当天请假 DM 名单（仅日期、ID、姓名） */
    @GetMapping("/calendar/leaves")
    public ApiResult<List<CalendarLeaveDayResponse>> calendarLeaves(@RequestParam int year,
                                                                     @RequestParam int month) {
        return ApiResult.success(leaveRecordService.calendarLeaves(year, month));
    }

    /** 查询剧本所有角色的可用DM候选及不可用原因 */
    @GetMapping("/characters/available-dms")
    public ApiResult<List<CharacterAvailableDmsResponse>> getAvailableDms(
            @RequestParam Long scriptId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate scheduleDate,
            @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime endTime,
            @RequestParam(required = false) Long excludeScheduleId) {
        return ApiResult.success(scheduleService.getAvailableDms(
                scriptId, scheduleDate, startTime, endDate != null ? endDate : scheduleDate,
                endTime, excludeScheduleId));
    }

    /** 修仙补贴预览（不落库） */
    @PostMapping("/night-preview")
    public ApiResult<NightSummaryResponse> nightPreview(@Valid @RequestBody NightPreviewRequest request) {
        return ApiResult.success(scheduleService.previewNight(request));
    }

    /** 实际结束时间核对（支持显式 null 撤回误录） */
    @PutMapping("/{id}/actual-end")
    public ApiResult<ScheduleResponse> actualEnd(@PathVariable("id") Long scheduleId,
                                                 @Valid @RequestBody ActualEndRequest request) {
        return ApiResult.success(scheduleService.updateActualEnd(scheduleId, request));
    }
}
