package com.dmstore.service;

import com.dmstore.dto.request.SeatActivityCreateRequest;
import com.dmstore.dto.request.SeatGrantRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.SeatActivityResponse;
import com.dmstore.dto.response.SeatGrantRecordResponse;
import com.dmstore.entity.SeatLockRecord;

public interface SeatActivityService {
    SeatActivityResponse create(SeatActivityCreateRequest request);
    SeatActivityResponse update(Long activityId, SeatActivityCreateRequest request);
    SeatActivityResponse getDetail(Long activityId);
    PageResult<SeatActivityResponse> queryPage(Integer page, Integer size, String keyword, Integer activityType, Integer status);
    void delete(Long activityId);
    void publish(Long activityId);
    void cancel(Long activityId);
    void grant(Long activityId, SeatGrantRequest request);
    PageResult<SeatGrantRecordResponse> queryGrantRecords(Integer page, Integer size, Long memberId, Long activityId);
    SeatGrantRecordResponse getGrantRecordDetail(Long grantId);
    SeatLockRecord lockSeats(Long memberId, Long scheduleId, Integer lockType, Integer lockCount, String remark);
    void releaseLock(Long lockId);
}
