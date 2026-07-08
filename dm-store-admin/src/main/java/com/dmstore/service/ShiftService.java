package com.dmstore.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ShiftCreateRequest;
import com.dmstore.dto.response.ShiftResponse;

import java.time.LocalDate;

public interface ShiftService {

    /** 创建值班 */
    ShiftResponse create(ShiftCreateRequest request);

    /** 更新值班 */
    ShiftResponse update(Long shiftId, ShiftCreateRequest request);

    /** 根据ID查询 */
    ShiftResponse getById(Long shiftId);

    /** 分页查询值班列表，按dmId/日期范围过滤 */
    Page<ShiftResponse> list(Integer page, Integer size, Long dmId,
                             LocalDate startDate, LocalDate endDate);

    /** 签到 */
    void checkIn(Long shiftId);

    /** 签退 */
    void checkOut(Long shiftId);
}
