package com.dmstore.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.LeaveResponse;
import com.dmstore.entity.LeaveRecord;

import java.time.LocalDate;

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
}
