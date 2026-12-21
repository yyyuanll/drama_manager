package com.dmstore.service.impl;

import com.dmstore.dto.LeaveCalendarRow;
import com.dmstore.dto.request.LeaveCreateRequest;
import com.dmstore.dto.response.CalendarLeaveDayResponse;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
import com.dmstore.entity.Schedule;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.LeaveRecordMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LeaveRecordServiceTest {

    @Mock private LeaveRecordMapper leaveRecordMapper;
    @Mock private DmStaffMapper dmStaffMapper;
    @Mock private ScheduleMapper scheduleMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private SecurityUtil securityUtil;
    @Mock private SnowflakeIdUtil snowflakeIdUtil;

    private LeaveRecordServiceImpl service;

    private static final Long STORE_ID = 1L;
    private static final Long DM_A = 301L;
    private static final Long DM_B = 302L;
    private static final Long DM_C = 303L;

    @BeforeEach
    void setUp() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), ZoneId.of("Asia/Shanghai"));
        service = new LeaveRecordServiceImpl(leaveRecordMapper, dmStaffMapper, scheduleMapper, storeMapper,
                securityUtil, snowflakeIdUtil, fixed);
        when(securityUtil.getCurrentStoreId()).thenReturn(STORE_ID);
        when(storeMapper.lockStore(any())).thenReturn(STORE_ID);
        when(snowflakeIdUtil.nextId()).thenReturn(9001L);
        when(leaveRecordMapper.insert(any(LeaveRecord.class))).thenReturn(1);
    }

    @Test
    void calendarLeaves_groupsByDayDedupAndSortsByDayRules() {
        List<LeaveCalendarRow> rows = List.of(
                row(DM_A, "小林", LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 31), null, null),
                row(DM_A, "小林", LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 31), LocalTime.of(9, 0), LocalTime.of(12, 0)),
                row(DM_B, "小周", LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1),
                        LocalTime.of(22, 0), LocalTime.of(0, 0)),
                row(DM_C, "小周", LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1),
                        LocalTime.of(22, 0), LocalTime.of(0, 1)));
        when(leaveRecordMapper.selectCalendarLeaves(any(), any(), any(), any())).thenReturn(rows);

        List<CalendarLeaveDayResponse> dec = service.calendarLeaves(2026, 12);
        assertThat(dec).hasSize(1);
        assertThat(dec.get(0).getDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        // 301 同人两条只计一次；同名不同人分别计入；按姓名、dmId 稳定排序
        assertThat(dec.get(0).getDms()).extracting(d -> d.getDmId())
                .containsExactly(DM_B, DM_C, DM_A);

        List<CalendarLeaveDayResponse> jan = service.calendarLeaves(2027, 1);
        // 12/31 22:00 ~ 1/1 00:00 不覆盖 1/1；结束 00:01 覆盖 1/1
        assertThat(jan).hasSize(1);
        assertThat(jan.get(0).getDate()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(jan.get(0).getDms()).extracting(d -> d.getDmId()).containsExactly(DM_C);
    }

    @Test
    void calendarLeaves_malformedTimeFieldsTreatedAsFullDay() {
        when(leaveRecordMapper.selectCalendarLeaves(any(), any(), any(), any())).thenReturn(List.of(
                row(DM_A, "小林", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10),
                        LocalTime.of(9, 0), null)));
        List<CalendarLeaveDayResponse> res = service.calendarLeaves(2026, 12);
        assertThat(res).hasSize(1);
        assertThat(res.get(0).getDate()).isEqualTo(LocalDate.of(2026, 12, 10));
    }

    @Test
    void calendarLeaves_noRecordsReturnsEmptyAndInvalidMonthRejected() {
        when(leaveRecordMapper.selectCalendarLeaves(any(), any(), any(), any())).thenReturn(List.of());
        assertThat(service.calendarLeaves(2026, 12)).isEmpty();

        assertThatThrownBy(() -> service.calendarLeaves(2026, 13))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST.getCode()));
        assertThatThrownBy(() -> service.calendarLeaves(0, 1))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void create_locksStoreBeforeAnyBusinessReadAndUsesLockingConflictQuery() {
        DmStaff staff = new DmStaff();
        staff.setDmId(DM_A);
        staff.setStoreId(STORE_ID);
        when(dmStaffMapper.selectById(DM_A)).thenReturn(staff);
        when(scheduleMapper.selectActiveByDmOverlapForUpdate(any(), any(), any(), any())).thenReturn(List.of());

        service.create(leaveRequest(DM_A, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 24)));

        InOrder order = inOrder(storeMapper, dmStaffMapper, scheduleMapper);
        order.verify(storeMapper).lockStore(STORE_ID);
        order.verify(dmStaffMapper).selectById(DM_A);
        order.verify(scheduleMapper).selectActiveByDmOverlapForUpdate(any(), any(), any(), any());
    }

    @Test
    void update_locksStoreBeforeReloadingRecordAndRejectsConflict() {
        LeaveRecord existing = new LeaveRecord();
        existing.setLeaveId(88L);
        existing.setDmId(DM_A);
        existing.setStoreId(STORE_ID);
        existing.setStatus(1);
        when(leaveRecordMapper.selectById(88L)).thenReturn(existing);
        DmStaff staff = new DmStaff();
        staff.setDmId(DM_A);
        staff.setStoreId(STORE_ID);
        when(dmStaffMapper.selectById(DM_A)).thenReturn(staff);
        Schedule conflict = new Schedule();
        conflict.setScheduleId(777L);
        when(scheduleMapper.selectActiveByDmOverlapForUpdate(any(), any(), any(), any()))
                .thenReturn(List.of(conflict));

        assertThatThrownBy(() -> service.update(88L,
                leaveRequest(DM_A, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 24))))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.SCHEDULE_CONFLICT.getCode()));

        InOrder order = inOrder(storeMapper, leaveRecordMapper, dmStaffMapper, scheduleMapper);
        order.verify(storeMapper).lockStore(STORE_ID);
        order.verify(leaveRecordMapper).selectById(88L);
        order.verify(dmStaffMapper).selectById(DM_A);
        order.verify(scheduleMapper).selectActiveByDmOverlapForUpdate(any(), any(), any(), any());
    }

    @Test
    void delete_locksStoreBeforeReadingRecord() {
        LeaveRecord existing = new LeaveRecord();
        existing.setLeaveId(88L);
        existing.setStoreId(STORE_ID);
        when(leaveRecordMapper.selectById(88L)).thenReturn(existing);

        service.delete(88L);

        InOrder order = inOrder(storeMapper, leaveRecordMapper);
        order.verify(storeMapper).lockStore(STORE_ID);
        order.verify(leaveRecordMapper).selectById(88L);
        order.verify(leaveRecordMapper).deleteById(any(Long.class));
    }

    @Test
    void create_rejectsUnpairedTimes() {
        LeaveCreateRequest req = leaveRequest(DM_A, LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 24));
        req.setStartTime(LocalTime.of(9, 0));
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.BAD_REQUEST.getCode()));
    }

    private LeaveCreateRequest leaveRequest(Long dmId, LocalDate start, LocalDate end) {
        LeaveCreateRequest req = new LeaveCreateRequest();
        req.setDmId(dmId);
        req.setLeaveType(1);
        req.setStartDate(start);
        req.setEndDate(end);
        req.setReason("事假");
        return req;
    }

    private LeaveCalendarRow row(Long dmId, String name, LocalDate start, LocalDate end,
                                 LocalTime st, LocalTime et) {
        LeaveCalendarRow r = new LeaveCalendarRow();
        r.setDmId(dmId);
        r.setDmName(name);
        r.setStartDate(start);
        r.setEndDate(end);
        r.setStartTime(st);
        r.setEndTime(et);
        return r;
    }
}
