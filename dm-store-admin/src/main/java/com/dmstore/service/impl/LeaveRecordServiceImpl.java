package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.LeaveResponse;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
import com.dmstore.entity.Schedule;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.LeaveRecordMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.LeaveRecordService;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LeaveRecordServiceImpl implements LeaveRecordService {

    private final LeaveRecordMapper leaveRecordMapper;
    private final DmStaffMapper dmStaffMapper;
    private final ScheduleMapper scheduleMapper;
    private final StoreMapper storeMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;
    private final Clock clock;

    @Override
    @Transactional
    public LeaveRecord create(LeaveCreateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        DmStaff staff = dmStaffMapper.selectById(request.getDmId());
        if (staff == null || !Objects.equals(staff.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        LocalDateTime[] interval = validateInterval(request);
        storeMapper.lockStore(storeId);
        checkScheduleConflict(storeId, request.getDmId(), interval[0], interval[1]);

        LeaveRecord record = new LeaveRecord();
        record.setLeaveId(snowflakeIdUtil.nextId());
        record.setDmId(request.getDmId());
        record.setStoreId(storeId);
        record.setLeaveType(request.getLeaveType());
        record.setStartDate(request.getStartDate());
        record.setEndDate(request.getEndDate());
        record.setStartTime(request.getStartTime());
        record.setEndTime(request.getEndTime());
        record.setReason(request.getReason());
        record.setStatus(LeaveStatusEnum.ACTIVE.getCode());
        LocalDateTime now = LocalDateTime.now(clock);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        leaveRecordMapper.insert(record);
        return record;
    }

    @Override
    @Transactional
    public LeaveRecord update(Long leaveId, LeaveCreateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        LeaveRecord record = leaveRecordMapper.selectById(leaveId);
        if (record == null || !Objects.equals(record.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.LEAVE_NOT_FOUND);
        }
        if (Objects.equals(record.getStatus(), LeaveStatusEnum.CANCELLED.getCode())) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "已取消的请假记录不可修改");
        }
        DmStaff staff = dmStaffMapper.selectById(request.getDmId());
        if (staff == null || !Objects.equals(staff.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        LocalDateTime[] interval = validateInterval(request);
        storeMapper.lockStore(storeId);
        checkScheduleConflict(storeId, request.getDmId(), interval[0], interval[1]);

        record.setDmId(request.getDmId());
        record.setLeaveType(request.getLeaveType());
        record.setStartDate(request.getStartDate());
        record.setEndDate(request.getEndDate());
        record.setStartTime(request.getStartTime());
        record.setEndTime(request.getEndTime());
        record.setReason(request.getReason());
        record.setUpdatedAt(LocalDateTime.now(clock));
        leaveRecordMapper.updateById(record);
        return record;
    }

    @Override
    @Transactional
    public void delete(Long leaveId) {
        Long storeId = securityUtil.getCurrentStoreId();
        LeaveRecord record = leaveRecordMapper.selectById(leaveId);
        if (record == null || !Objects.equals(record.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.LEAVE_NOT_FOUND);
        }
        leaveRecordMapper.deleteById(leaveId);
    }

    @Override
    public Page<LeaveResponse> list(Integer page, Integer size, Long dmId, Integer status,
                                     LocalDate startDate, LocalDate endDate) {
        Long storeId = securityUtil.getCurrentStoreId();
        LambdaQueryWrapper<LeaveRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LeaveRecord::getStoreId, storeId);
        if (dmId != null) {
            wrapper.eq(LeaveRecord::getDmId, dmId);
        }
        if (status != null) {
            wrapper.eq(LeaveRecord::getStatus, status);
        }
        if (startDate != null) {
            wrapper.ge(LeaveRecord::getEndDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(LeaveRecord::getStartDate, endDate);
        }
        wrapper.orderByDesc(LeaveRecord::getCreatedAt);

        Page<LeaveRecord> pg = new Page<>(page, size);
        Page<LeaveRecord> result = leaveRecordMapper.selectPage(pg, wrapper);

        List<LeaveResponse> records = result.getRecords().stream()
                .map(r -> {
                    LeaveResponse rsp = LeaveResponse.from(r);
                    DmStaff staff = dmStaffMapper.selectById(r.getDmId());
                    if (staff != null) {
                        rsp.setDmName(staff.getName());
                    }
                    return rsp;
                })
                .collect(Collectors.toList());

        Page<LeaveResponse> responsePage = new Page<>(page, size, result.getTotal());
        responsePage.setRecords(records);
        return responsePage;
    }

    @Override
    public LeaveRecord getById(Long leaveId) {
        LeaveRecord record = leaveRecordMapper.selectById(leaveId);
        if (record == null) {
            throw new BusinessException(ErrorCode.LEAVE_NOT_FOUND);
        }
        return record;
    }

    private LocalDateTime[] validateInterval(LeaveCreateRequest request) {
        if (request.getStartDate() == null || request.getEndDate() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "请假日期不能为空");
        }
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "请假结束日期不能早于开始日期");
        }
        boolean hasStart = request.getStartTime() != null;
        boolean hasEnd = request.getEndTime() != null;
        if (hasStart != hasEnd) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "请假开始时间与结束时间需同时填写或同时为空");
        }
        LocalDateTime startAt;
        LocalDateTime endAt;
        if (hasStart) {
            startAt = LocalDateTime.of(request.getStartDate(), request.getStartTime());
            endAt = LocalDateTime.of(request.getEndDate(), request.getEndTime());
        } else {
            startAt = request.getStartDate().atStartOfDay();
            endAt = request.getEndDate().plusDays(1).atStartOfDay();
        }
        if (!endAt.isAfter(startAt)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "请假结束时间必须晚于开始时间");
        }
        return new LocalDateTime[]{startAt, endAt};
    }

    private void checkScheduleConflict(Long storeId, Long dmId, LocalDateTime startAt, LocalDateTime endAt) {
        List<Schedule> conflicts = scheduleMapper.selectActiveByDmOverlap(storeId, dmId, startAt, endAt);
        if (!conflicts.isEmpty()) {
            String ids = conflicts.stream().map(s -> String.valueOf(s.getScheduleId()))
                    .collect(Collectors.joining(","));
            throw new BusinessException(ErrorCode.SCHEDULE_CONFLICT.getCode(),
                    "该DM在请假时段已有排班（排班ID: " + ids + "），请先调整排班");
        }
    }
}
