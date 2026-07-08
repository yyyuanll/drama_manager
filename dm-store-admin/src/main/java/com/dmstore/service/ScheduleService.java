package com.dmstore.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.ScheduleResponse;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ScheduleService {

    /** 创建排班 */
    ScheduleResponse create(ScheduleCreateRequest request);

    /** 更新排班 */
    ScheduleResponse update(Long scheduleId, ScheduleCreateRequest request);

    /** 删除排班 */
    void delete(Long scheduleId);

    /** 分页查询排班列表，按日期范围过滤 */
    Page<ScheduleResponse> list(Integer page, Integer size, LocalDate startDate, LocalDate endDate);

    /** 根据ID查询排班详情 */
    ScheduleResponse getById(Long scheduleId);

    /** 按月份查询排班日历 */
    List<ScheduleResponse> calendar(int year, int month);

    /** 查询剧本每个主角角色在当前时段可用的DM列表 */
    List<CharacterAvailableDmsResponse> getAvailableDms(Long scriptId, LocalDate scheduleDate,
                                                         LocalTime startTime, LocalTime endTime,
                                                         Long excludeScheduleId);
}
