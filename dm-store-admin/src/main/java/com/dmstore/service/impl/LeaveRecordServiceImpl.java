package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.LeaveCalendarRow;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.CalendarLeaveDayResponse;
import com.dmstore.dto.response.CalendarLeaveDmResponse;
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
import com.dmstore.service.support.LeaveTimeSupport;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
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
        // 纯参数校验可先于加锁；锁必须在任何业务普通查询前取得
        LocalDateTime[] interval = validateInterval(request);
        storeMapper.lockStore(storeId);
        DmStaff staff = dmStaffMapper.selectById(request.getDmId());
        if (staff == null || !Objects.equals(staff.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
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
        LocalDateTime[] interval = validateInterval(request);
        storeMapper.lockStore(storeId);
        // 锁内重查记录与当前状态，避免编辑旧记录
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
        storeMapper.lockStore(storeId);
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

    @Override
    public List<CalendarLeaveDayResponse> calendarLeaves(int year, int month) {
        YearMonth yearMonth;
        try {
            if (year < 1900 || year > 9999) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "年份无效");
            }
            yearMonth = YearMonth.of(year, month);
        } catch (DateTimeException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "月份无效");
        }
        Long storeId = securityUtil.getCurrentStoreId();
        LocalDate firstDay = yearMonth.atDay(1);
        LocalDate nextMonthStart = yearMonth.plusMonths(1).atDay(1);
        LocalDate lastDay = yearMonth.atEndOfMonth();

        List<LeaveCalendarRow> rows = leaveRecordMapper.selectCalendarLeaves(
                storeId, firstDay, nextMonthStart, LeaveStatusEnum.ACTIVE.getCode());
        Map<LocalDate, Map<Long, String>> byDay = new TreeMap<>();
        if (rows != null) {
            for (LeaveCalendarRow row : rows) {
                if (row == null || row.getDmId() == null || row.getStartDate() == null || row.getEndDate() == null) {
                    continue;
                }
                LeaveTimeSupport.Interval interval = LeaveTimeSupport.of(
                        row.getStartDate(), row.getEndDate(), row.getStartTime(), row.getEndTime());
                if (interval.malformed()) {
                    log.warn("请假记录时间字段不成对，按整日假处理：dmId={}, startDate={}, endDate={}",
                            row.getDmId(), row.getStartDate(), row.getEndDate());
                }
                LocalDate from = row.getStartDate().isBefore(firstDay) ? firstDay : row.getStartDate();
                LocalDate to = row.getEndDate().isAfter(lastDay) ? lastDay : row.getEndDate();
                if (to.isBefore(from)) {
                    continue;
                }
                String dmName = row.getDmName() != null ? row.getDmName() : ("DM" + row.getDmId());
                for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
                    if (!interval.overlapsDay(day)) {
                        continue;
                    }
                    byDay.computeIfAbsent(day, k -> new LinkedHashMap<>())
                            .putIfAbsent(row.getDmId(), dmName);
                }
            }
        }
        List<CalendarLeaveDayResponse> result = new ArrayList<>();
        for (Map.Entry<LocalDate, Map<Long, String>> e : byDay.entrySet()) {
            List<CalendarLeaveDmResponse> dms = e.getValue().entrySet().stream()
                    .map(dm -> new CalendarLeaveDmResponse(dm.getKey(), dm.getValue()))
                    .sorted(Comparator.comparing(CalendarLeaveDmResponse::getDmName,
                                    Comparator.nullsLast(String::compareTo))
                            .thenComparing(CalendarLeaveDmResponse::getDmId))
                    .collect(Collectors.toList());
            if (!dms.isEmpty()) {
                result.add(new CalendarLeaveDayResponse(e.getKey(), dms));
            }
        }
        return result;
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
        List<Schedule> conflicts = scheduleMapper.selectActiveByDmOverlapForUpdate(storeId, dmId, startAt, endAt);
        if (conflicts != null && !conflicts.isEmpty()) {
            String ids = conflicts.stream().map(s -> String.valueOf(s.getScheduleId()))
                    .collect(Collectors.joining(","));
            throw new BusinessException(ErrorCode.SCHEDULE_CONFLICT.getCode(),
                    "该DM在请假时段已有排班（排班ID: " + ids + "），请先调整排班");
        }
    }
}
