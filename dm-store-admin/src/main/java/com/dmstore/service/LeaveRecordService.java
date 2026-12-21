package com.dmstore.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.CalendarLeaveDayResponse;
import com.dmstore.dto.response.LeaveResponse;
import com.dmstore.entity.LeaveRecord;

import java.time.LocalDate;
import java.util.List;

public interface LeaveRecordService {

    /** 创建请假申请 */
    LeaveRecord create(LeaveCreateRequest request);

    /** 更新请假申请 */
    LeaveRecord update(Long leaveId, LeaveCreateRequest request);

    /** 删除请假记录 */
    void delete(Long leaveId);

    /** 分页查询请假列表，可按dmId/status/日期范围过滤 */
    Page<LeaveResponse> list(Integer page, Integer size, Long dmId, Integer status,
                             LocalDate startDate, LocalDate endDate);

    /** 根据ID查询 */
    LeaveRecord getById(Long leaveId);

    /** 排班日历月度请假名单（仅当前登录门店，一个月内按日分组） */
    List<CalendarLeaveDayResponse> calendarLeaves(int year, int month);
}
