package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.dmstore.dto.NightRuleRow;
import com.dmstore.dto.request.CharacterAssignmentItem;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.ScheduleResponse;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.ScheduleCharacterAssignment;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.LeaveRecordMapper;
import com.dmstore.mapper.NightShiftConfigMapper;
import com.dmstore.mapper.NightShiftOverrideMapper;
import com.dmstore.mapper.PayslipMapper;
import com.dmstore.mapper.ScheduleCharacterAssignmentMapper;
import com.dmstore.mapper.ScheduleEndLogMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.SeatLockRecordMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.PayrollService;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScheduleServiceImplTest {

    @Mock private ScheduleMapper scheduleMapper;
    @Mock private ScheduleCharacterAssignmentMapper assignmentMapper;
    @Mock private ScheduleEndLogMapper scheduleEndLogMapper;
    @Mock private DmStaffMapper dmStaffMapper;
    @Mock private ScriptMapper scriptMapper;
    @Mock private ScriptCharacterMapper scriptCharacterMapper;
    @Mock private LeaveRecordMapper leaveRecordMapper;
    @Mock private DmSkillMapper dmSkillMapper;
    @Mock private NightShiftConfigMapper nightShiftConfigMapper;
    @Mock private NightShiftOverrideMapper nightShiftOverrideMapper;
    @Mock private SeatLockRecordMapper seatLockRecordMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private PayslipMapper payslipMapper;
    @Mock private PayrollService payrollService;
    @Mock private SecurityUtil securityUtil;
    @Mock private SnowflakeIdUtil snowflakeIdUtil;

    private ScheduleServiceImpl scheduleService;
    private final NightAllowanceCalculator calculator = new NightAllowanceCalculator();
    private final Map<Long, Schedule> storedSchedules = new HashMap<>();
    private final List<ScheduleCharacterAssignment> storedAssignments = new ArrayList<>();
    private final AtomicLong idSeq = new AtomicLong(1000);

    private static final Long STORE_ID = 1L;
    private static final Long USER_ID = 100L;
    private static final Long DM_A_ID = 10L;
    private static final Long DM_B_ID = 20L;
    private static final Long DM_C_ID = 30L;
    private static final Long SCRIPT_ID = 200L;
    private static final Long CHAR_LEAD1 = 301L;
    private static final Long CHAR_LEAD2 = 302L;
    private static final Long CHAR_SUPPORT = 303L;
    private static final Long CHAR_CAMEO = 304L;
    private static final LocalDate DATE_7_10 = LocalDate.of(2026, 7, 10);
    private static final LocalDate DATE_7_11 = LocalDate.of(2026, 7, 11);

    private DmStaff dmA, dmB, dmC;
    private List<ScriptCharacter> chars;

    @BeforeEach
    void setUp() {
        storedSchedules.clear();
        storedAssignments.clear();
        Clock fixed = Clock.fixed(Instant.parse("2026-07-10T10:00:00Z"), ZoneId.of("Asia/Shanghai"));
        scheduleService = new ScheduleServiceImpl(
                scheduleMapper, assignmentMapper, scheduleEndLogMapper, dmStaffMapper, scriptMapper,
                scriptCharacterMapper, leaveRecordMapper, dmSkillMapper, nightShiftConfigMapper,
                nightShiftOverrideMapper, seatLockRecordMapper, storeMapper, payslipMapper,
                payrollService, calculator, securityUtil, snowflakeIdUtil, fixed);

        dmA = buildDm(DM_A_ID, "A", 1);
        dmB = buildDm(DM_B_ID, "B", 1);
        dmC = buildDm(DM_C_ID, "C", 1);
        chars = List.of(
                buildChar(CHAR_LEAD1, "X-主1", 1, 15000, true),
                buildChar(CHAR_LEAD2, "X-主2", 1, 12000, true),
                buildChar(CHAR_SUPPORT, "X-配1", 2, 6000, true),
                buildChar(CHAR_CAMEO, "X-客1", 3, 3000, false));

        when(securityUtil.getCurrentStoreId()).thenReturn(STORE_ID);
        when(securityUtil.getCurrentUserId()).thenReturn(USER_ID);
        when(storeMapper.lockStore(any())).thenReturn(STORE_ID);

        Script script = new Script();
        script.setScriptId(SCRIPT_ID);
        script.setStoreId(STORE_ID);
        script.setName("X");
        script.setStatus(1);
        script.setRowVersion(2);
        script.setPlayerMin(1);
        script.setPlayerMax(10);
        when(scriptMapper.selectById(SCRIPT_ID)).thenReturn(script);

        when(scriptCharacterMapper.selectList(any())).thenReturn(chars);
        NightRuleRow rule = new NightRuleRow();
        rule.setScriptId(SCRIPT_ID);
        rule.setStoreId(STORE_ID);
        rule.setTier1Start(LocalTime.of(22, 0));
        rule.setTier1End(LocalTime.of(23, 59, 59));
        rule.setFee1(500);
        rule.setTier2Start(LocalTime.of(0, 0));
        rule.setTier2End(LocalTime.of(1, 59, 59));
        rule.setFee2(1000);
        rule.setTier3Start(LocalTime.of(2, 0));
        rule.setTier3End(LocalTime.of(5, 59, 59));
        rule.setFee3(1500);
        when(nightShiftConfigMapper.selectEffectiveRule(any(), any(), any())).thenReturn(rule);

        when(dmStaffMapper.selectBatchIds(anyCollection())).thenReturn(List.of(dmA, dmB, dmC));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dmA, dmB, dmC));
        when(leaveRecordMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(dmSkillMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(scheduleMapper.selectMajorRoleConflicts(any(), anyList(), any(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(scheduleMapper.selectRoomConflicts(any(), any(), any(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(scheduleMapper.selectLeadConflictScheduleIds(any(), anyList(), any(), any(), any()))
                .thenReturn(Collections.emptyList());
        when(scheduleMapper.selectById(any())).thenAnswer(inv -> storedSchedules.get((Long) inv.getArgument(0)));
        when(scheduleMapper.insert(any(Schedule.class))).thenAnswer(inv -> {
            Schedule s = inv.getArgument(0);
            storedSchedules.put(s.getScheduleId(), s);
            return 1;
        });
        when(assignmentMapper.insert(any(ScheduleCharacterAssignment.class))).thenAnswer(inv -> {
            ScheduleCharacterAssignment a = inv.getArgument(0);
            storedAssignments.add(a);
            return 1;
        });
        when(assignmentMapper.selectList(any())).thenAnswer(inv -> {
            Wrapper<?> w = inv.getArgument(0);
            return new ArrayList<>(storedAssignments);
        });
        when(snowflakeIdUtil.nextId()).thenAnswer(inv -> idSeq.incrementAndGet());
    }

    // ========== 请假 ==========

    @Test
    void L1_dmOnLeave_shouldFail() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, null, null);
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_ON_LEAVE.getCode()));
    }

    @Test
    void L2_nextDayLeaveBlocksCrossMidnightSchedule() {
        mockLeave(DM_A_ID, DATE_7_11, DATE_7_11, LocalTime.of(1, 0), LocalTime.of(3, 0));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_11, LocalTime.of(23, 0), LocalTime.of(2, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_ON_LEAVE.getCode()));
    }

    @Test
    void L3_morningLeaveDoesNotBlockAfternoon() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LocalTime.of(9, 0), LocalTime.of(12, 0));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ========== 多主角 / 分配 ==========

    @Test
    void M4_sameDmMultipleLeadRoles_shouldSucceed() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_A_ID)));
        ScheduleResponse resp = scheduleService.create(req);
        assertThat(resp.getCharacterAssignments()).hasSize(2);
        assertThat(resp.getCharacterAssignments()).allMatch(a -> a.getDmId().equals(DM_A_ID));
    }

    @Test
    void M5_emptyAssignments_shouldFail() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                Collections.emptyList());
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.INVALID_ASSIGNMENT.getCode()));
    }

    @Test
    void missingLeadAssignment_shouldFail() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.CHARACTER_ASSIGNMENT_REQUIRED.getCode()));
    }

    @Test
    void duplicateCharacterAssignment_shouldFail() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD1, DM_B_ID), assign(CHAR_LEAD2, DM_C_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.INVALID_ASSIGNMENT.getCode()));
    }

    @Test
    void dmNotActive_shouldFail() {
        when(dmStaffMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(buildDm(DM_A_ID, "A", 3), dmB, dmC));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    // ========== 技能 ==========

    @Test
    void S1_dmLacksConfiguredSkill_shouldFail() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(buildSkill(DM_A_ID, CHAR_LEAD1)));
        when(dmStaffMapper.selectBatchIds(anyCollection())).thenReturn(List.of(dmA, dmB, dmC));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_B_ID), assign(CHAR_LEAD2, DM_A_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode());
                    assertThat(be.getMessage()).contains("B").contains("X-主1").contains("技能");
                });
    }

    @Test
    void S2_dmWithSkill_shouldSucceed() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(buildSkill(DM_A_ID, CHAR_LEAD1)));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ========== 冲突 ==========

    @Test
    void crossScheduleMajorConflict_shouldFail() {
        com.dmstore.dto.ConflictRow row = new com.dmstore.dto.ConflictRow();
        row.setScheduleId(999L);
        row.setDmId(DM_A_ID);
        row.setStartsAt(LocalDateTime.of(DATE_7_10, LocalTime.of(23, 0)));
        row.setEndsAt(LocalDateTime.of(DATE_7_11, LocalTime.of(2, 0)));
        when(scheduleMapper.selectMajorRoleConflicts(any(), anyList(), any(), any(), any()))
                .thenReturn(List.of(row));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_11, LocalTime.of(23, 0), LocalTime.of(2, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.MAJOR_ROLE_CONFLICT.getCode()));
    }

    @Test
    void roomConflict_shouldFail() {
        com.dmstore.dto.ConflictRow row = new com.dmstore.dto.ConflictRow();
        row.setScheduleId(998L);
        row.setStartsAt(LocalDateTime.of(DATE_7_10, LocalTime.of(14, 0)));
        row.setEndsAt(LocalDateTime.of(DATE_7_10, LocalTime.of(17, 0)));
        when(scheduleMapper.selectRoomConflicts(any(), any(), any(), any(), any())).thenReturn(List.of(row));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        req.setRoomName(" A厅 ");
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.ROOM_CONFLICT.getCode()));
    }

    @Test
    void blankRoomSkipsConflictCheck() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        req.setRoomName("   ");
        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void staleScriptVersion_shouldFail() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        req.setScriptVersion(1L);
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.STALE_VERSION.getCode()));
    }

    @Test
    void nightCalculation_distributesAndSnapshotsOnCreate() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_11, LocalTime.of(21, 0), LocalTime.of(1, 30),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_A_ID),
                        assign(CHAR_SUPPORT, DM_B_ID), assign(CHAR_CAMEO, DM_C_ID)));
        ScheduleResponse resp = scheduleService.create(req);
        // 结束 01:30 命中第二档 10 元；合资格 DM: A、B
        assertThat(resp.getIsNightShift()).isEqualTo(1);
        assertThat(resp.getNightTier()).isEqualTo(2);
        assertThat(resp.getNightSummary().getPoolAmount()).isEqualTo("10.00");
        assertThat(resp.getNightSummary().getDistributedAmount()).isEqualTo("10.00");
        assertThat(resp.getNightSummary().getRecipientCount()).isEqualTo(2);
        assertThat(resp.getNightSummary().getShares()).hasSize(2);
        assertThat(resp.getNightSummary().getShares())
                .extracting(s -> s.getAmount()).containsExactly("5.00", "5.00");
    }

    @Test
    void outsideNightWindow_noAllowance() {
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        ScheduleResponse resp = scheduleService.create(req);
        assertThat(resp.getIsNightShift()).isEqualTo(0);
        assertThat(resp.getNightExtra()).isEqualTo("0.00");
        assertThat(resp.getNightSummary().getHints()).contains("时段外");
    }

    // ========== 候选 DM ==========

    @Test
    void availableDms_returnsReasons() {
        when(leaveRecordMapper.selectList(any())).thenAnswer(inv -> {
            LeaveRecord lv = new LeaveRecord();
            lv.setLeaveId(1L);
            lv.setDmId(DM_A_ID);
            lv.setStoreId(STORE_ID);
            lv.setStartDate(DATE_7_10);
            lv.setEndDate(DATE_7_10);
            lv.setStatus(LeaveStatusEnum.ACTIVE.getCode());
            return List.of(lv);
        });
        com.dmstore.dto.ConflictRow conflict = new com.dmstore.dto.ConflictRow();
        conflict.setDmId(DM_B_ID);
        when(scheduleMapper.selectLeadConflictScheduleIds(any(), anyList(), any(), any(), any()))
                .thenReturn(List.of(conflict));

        List<CharacterAvailableDmsResponse> result = scheduleService.getAvailableDms(
                SCRIPT_ID, DATE_7_10, LocalTime.of(14, 0), DATE_7_10, LocalTime.of(17, 0), null);
        assertThat(result).hasSize(4);
        CharacterAvailableDmsResponse lead1 = result.get(0);
        assertThat(lead1.getCharacterId()).isEqualTo(CHAR_LEAD1);
        assertThat(lead1.getAvailableDms()).hasSize(3);
        assertThat(findDm(lead1, DM_A_ID).getUnavailableReasons()).contains("ON_LEAVE");
        assertThat(findDm(lead1, DM_B_ID).getUnavailableReasons()).contains("MAJOR_CONFLICT");
        assertThat(findDm(lead1, DM_C_ID).isAvailable()).isTrue();
    }

    @Test
    void availableDms_skillReasonForLeadOnly() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(buildSkill(DM_A_ID, CHAR_LEAD1)));
        List<CharacterAvailableDmsResponse> result = scheduleService.getAvailableDms(
                SCRIPT_ID, DATE_7_10, LocalTime.of(14, 0), DATE_7_10, LocalTime.of(17, 0), null);
        CharacterAvailableDmsResponse lead1 = result.get(0);
        assertThat(findDm(lead1, DM_A_ID).isAvailable()).isTrue();
        assertThat(findDm(lead1, DM_B_ID).getUnavailableReasons()).contains("SKILL");
        // 配角不限制技能
        CharacterAvailableDmsResponse support = result.get(2);
        assertThat(findDm(support, DM_B_ID).getUnavailableReasons()).doesNotContain("SKILL");
    }

    // ========== 辅助 ==========

    private ScheduleCreateRequest buildRequest(LocalDate startDate, LocalDate endDate,
                                                LocalTime startTime, LocalTime endTime,
                                                List<CharacterAssignmentItem> assignments) {
        ScheduleCreateRequest req = new ScheduleCreateRequest();
        req.setScriptId(SCRIPT_ID);
        req.setScriptVersion(2L);
        req.setScheduleDate(startDate);
        req.setStartTime(startTime);
        req.setEndDate(endDate);
        req.setEndTime(endTime);
        req.setPlayerCount(6);
        req.setCharacterAssignments(assignments);
        return req;
    }

    private CharacterAssignmentItem assign(Long characterId, Long dmId) {
        CharacterAssignmentItem item = new CharacterAssignmentItem();
        item.setCharacterId(characterId);
        item.setDmId(dmId);
        return item;
    }

    private DmStaff buildDm(Long dmId, String name, int status) {
        DmStaff dm = new DmStaff();
        dm.setDmId(dmId);
        dm.setStoreId(STORE_ID);
        dm.setName(name);
        dm.setStatus(status);
        return dm;
    }

    private ScriptCharacter buildChar(Long charId, String name, int roleType, int payCents, boolean eligible) {
        ScriptCharacter c = new ScriptCharacter();
        c.setCharacterId(charId);
        c.setScriptId(SCRIPT_ID);
        c.setStoreId(STORE_ID);
        c.setName(name);
        c.setRoleType(roleType);
        c.setRolePayCents(payCents);
        c.setNightEligible(eligible);
        return c;
    }

    private DmSkill buildSkill(Long dmId, Long charId) {
        DmSkill s = new DmSkill();
        s.setSkillId(1L);
        s.setDmId(dmId);
        s.setSkillType(3);
        s.setRefId(SCRIPT_ID);
        s.setCharacterId(charId);
        s.setProficiency(3);
        return s;
    }

    private void mockLeave(Long dmId, LocalDate start, LocalDate end, LocalTime st, LocalTime et) {
        LeaveRecord lv = new LeaveRecord();
        lv.setLeaveId(1L);
        lv.setDmId(dmId);
        lv.setStoreId(STORE_ID);
        lv.setStartDate(start);
        lv.setEndDate(end);
        lv.setStartTime(st);
        lv.setEndTime(et);
        lv.setStatus(LeaveStatusEnum.ACTIVE.getCode());
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(lv));
    }

    private static com.dmstore.dto.response.AvailableDmResponse findDm(
            CharacterAvailableDmsResponse charDms, Long dmId) {
        return charDms.getAvailableDms().stream()
                .filter(d -> d.getDmId().equals(dmId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("DM " + dmId + " not found"));
    }
}
