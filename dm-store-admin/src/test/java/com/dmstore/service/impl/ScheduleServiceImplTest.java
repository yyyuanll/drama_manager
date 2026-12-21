package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.dmstore.dto.NightTierRow;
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
import com.dmstore.mapper.PayslipMapper;
import com.dmstore.mapper.ScheduleCharacterAssignmentMapper;
import com.dmstore.mapper.ScheduleEndLogMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.ScriptNightTierMapper;
import com.dmstore.mapper.SeatLockRecordMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.PayrollService;
import com.dmstore.service.support.DmSkillMatcher;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.service.support.NightTierCalculator;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScheduleServiceImplTest {

    @BeforeAll
    static void initMybatisTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "test");
        TableInfoHelper.initTableInfo(assistant, Schedule.class);
        TableInfoHelper.initTableInfo(assistant, ScheduleCharacterAssignment.class);
        TableInfoHelper.initTableInfo(assistant, DmSkill.class);
        TableInfoHelper.initTableInfo(assistant, DmStaff.class);
    }

    @Mock private ScheduleMapper scheduleMapper;
    @Mock private ScheduleCharacterAssignmentMapper assignmentMapper;
    @Mock private ScheduleEndLogMapper scheduleEndLogMapper;
    @Mock private DmStaffMapper dmStaffMapper;
    @Mock private ScriptMapper scriptMapper;
    @Mock private ScriptCharacterMapper scriptCharacterMapper;
    @Mock private LeaveRecordMapper leaveRecordMapper;
    @Mock private DmSkillMapper dmSkillMapper;
    @Mock private ScriptNightTierMapper scriptNightTierMapper;
    @Mock private SeatLockRecordMapper seatLockRecordMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private PayslipMapper payslipMapper;
    @Mock private PayrollService payrollService;
    @Mock private SecurityUtil securityUtil;
    @Mock private SnowflakeIdUtil snowflakeIdUtil;

    private ScheduleServiceImpl scheduleService;
    private final NightAllowanceCalculator calculator = new NightAllowanceCalculator();
    private final NightTierCalculator nightTierCalculator = new NightTierCalculator();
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
    private static final LocalDate DATE_7_09 = LocalDate.of(2026, 7, 9);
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
                scriptCharacterMapper, leaveRecordMapper, dmSkillMapper, scriptNightTierMapper,
                seatLockRecordMapper, storeMapper, payslipMapper, payrollService, calculator,
                nightTierCalculator, new DmSkillMatcher(dmSkillMapper), securityUtil, snowflakeIdUtil, fixed);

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
        when(scriptNightTierMapper.selectEffectiveTiers(any(), any(), any())).thenReturn(nightTierRows());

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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ========== 多主角 / 分配 ==========

    @Test
    void M4_sameDmMultipleLeadRoles_shouldSucceed() {
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.CHARACTER_ASSIGNMENT_REQUIRED.getCode()));
    }

    @Test
    void duplicateCharacterAssignment_shouldFail() {
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    // ========== 技能（严格：必须精确到角色，无技能不放行） ==========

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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ========== 冲突 ==========

    @Test
    void crossScheduleMajorConflict_shouldFail() {
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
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

    // ========== 修仙计算（dayOffset 模型） ==========

    @Test
    void nightCalculation_distributesAndSnapshotsOnCreate() {
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_11, LocalTime.of(21, 0), LocalTime.of(1, 30),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_A_ID),
                        assign(CHAR_SUPPORT, DM_B_ID), assign(CHAR_CAMEO, DM_C_ID)));
        ScheduleResponse resp = scheduleService.create(req);
        // 结束次日 01:30 命中第二档 10 元；合资格 DM: A、B（去重）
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
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        ScheduleResponse resp = scheduleService.create(req);
        assertThat(resp.getIsNightShift()).isEqualTo(0);
        assertThat(resp.getNightExtra()).isEqualTo("0.00");
        assertThat(resp.getNightSummary().getHints()).contains("时段外");
    }

    // ========== 候选 DM（严格匹配，只返回可用 DM） ==========

    @Test
    void availableDms_leadNoSkill_emptyAndReason() {
        when(dmSkillMapper.selectList(any())).thenReturn(Collections.emptyList());
        List<CharacterAvailableDmsResponse> result = scheduleService.getAvailableDms(
                SCRIPT_ID, DATE_7_10, LocalTime.of(14, 0), DATE_7_10, LocalTime.of(17, 0), null);
        CharacterAvailableDmsResponse lead1 = result.get(0);
        assertThat(lead1.getReasonCode()).isEqualTo("NO_SKILL");
        assertThat(lead1.getAvailableDms()).isEmpty();
        // 配角/客串不要求技能，列出在职 DM
        CharacterAvailableDmsResponse support = result.get(2);
        assertThat(support.getAvailableDms()).extracting(d -> d.getDmId())
                .containsExactlyInAnyOrder(DM_A_ID, DM_B_ID, DM_C_ID);
    }

    @Test
    void availableDms_conflictExcludedFromLead() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(buildSkill(DM_A_ID, CHAR_LEAD1),
                buildSkill(DM_B_ID, CHAR_LEAD1)));
        com.dmstore.dto.ConflictRow conflict = new com.dmstore.dto.ConflictRow();
        conflict.setDmId(DM_B_ID);
        when(scheduleMapper.selectLeadConflictScheduleIds(any(), anyList(), any(), any(), any()))
                .thenReturn(List.of(conflict));

        List<CharacterAvailableDmsResponse> result = scheduleService.getAvailableDms(
                SCRIPT_ID, DATE_7_10, LocalTime.of(14, 0), DATE_7_10, LocalTime.of(17, 0), null);
        CharacterAvailableDmsResponse lead1 = result.get(0);
        assertThat(lead1.getAvailableDms()).extracting(d -> d.getDmId())
                .containsExactly(DM_A_ID);
    }

    @Test
    void availableDms_onLeaveExcludedFromAllRoles() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(buildSkill(DM_A_ID, CHAR_LEAD1)));
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, null, null);
        List<CharacterAvailableDmsResponse> result = scheduleService.getAvailableDms(
                SCRIPT_ID, DATE_7_10, LocalTime.of(14, 0), DATE_7_10, LocalTime.of(17, 0), null);
        CharacterAvailableDmsResponse lead1 = result.get(0);
        assertThat(lead1.getAvailableDms()).isEmpty();
        CharacterAvailableDmsResponse support = result.get(2);
        assertThat(support.getAvailableDms()).extracting(d -> d.getDmId())
                .containsExactlyInAnyOrder(DM_B_ID, DM_C_ID);
    }

    // ========== 整本技能 / 在职边界 / 已取消场次 ==========

    @Test
    void wholeBookSkill_allowsBothLeadsForSameDm() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(wholeBookSkill(DM_A_ID)));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_A_ID)));
        ScheduleResponse resp = scheduleService.create(req);
        assertThat(resp.getCharacterAssignments()).hasSize(2);
        assertThat(resp.getCharacterAssignments()).allMatch(a -> a.getDmId().equals(DM_A_ID));
    }

    @Test
    void wholeBookSkill_updateAlsoRechecksAndSucceeds() {
        Schedule existing = existingSchedule();
        existing.setStatus(2);
        existing.setRowVersion(0);
        when(scheduleMapper.lockById(STORE_ID, 500L)).thenReturn(existing);
        when(scheduleMapper.selectById(any())).thenReturn(existing);
        when(scheduleMapper.update(any(), any())).thenReturn(1);
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(wholeBookSkill(DM_A_ID)));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_A_ID)));
        req.setRowVersion(0);
        ScheduleResponse resp = scheduleService.update(500L, req);
        assertThat(resp.getCharacterAssignments()).hasSize(2);
    }

    @Test
    void unauthorizedRoleForDm_rejectedOnCreate() {
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(wholeBookSkill(DM_A_ID)));
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_B_ID), assign(CHAR_LEAD2, DM_A_ID)));
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    @Test
    void employmentDateBoundariesSharedWithCandidates() {
        when(dmSkillMapper.selectList(any())).thenReturn(bothLeadSkills());

        // 入职日为空：拒绝（不扩大范围）
        dmA.setJoinedAt(null);
        when(dmStaffMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(dmA, dmB, dmC));
        ScheduleCreateRequest nullJoined = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        assertThatThrownBy(() -> scheduleService.create(nullJoined))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));

        // 入职日晚于开场日：拒绝
        dmA.setJoinedAt(DATE_7_11);
        assertThatThrownBy(() -> scheduleService.create(nullJoined))
                .isInstanceOf(BusinessException.class);

        // 入职日当天可排
        dmA.setJoinedAt(DATE_7_10);
        assertThatCode(() -> scheduleService.create(nullJoined)).doesNotThrowAnyException();

        // 离职日早于开场日：拒绝；离职日当天可排
        dmA.setLeftAt(DATE_7_09);
        assertThatThrownBy(() -> scheduleService.create(nullJoined))
                .isInstanceOf(BusinessException.class);
        dmA.setLeftAt(DATE_7_10);
        assertThatCode(() -> scheduleService.create(nullJoined)).doesNotThrowAnyException();
    }

    @Test
    void updateRechecksSkillsFromDbAndRejectsWhenRevoked() {
        Schedule existing = existingSchedule();
        when(scheduleMapper.lockById(STORE_ID, 500L)).thenReturn(existing);
        when(dmSkillMapper.selectList(any())).thenReturn(Collections.emptyList());
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        req.setRowVersion(0);
        assertThatThrownBy(() -> scheduleService.update(500L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
        verify(scheduleMapper, never()).update(any(), any());
    }

    @Test
    void updateCancelledSchedule_rejectedWithoutWrites() {
        Schedule cancelled = existingSchedule();
        cancelled.setStatus(5);
        cancelled.setRowVersion(3);
        when(scheduleMapper.lockById(STORE_ID, 500L)).thenReturn(cancelled);
        ScheduleCreateRequest req = buildRequest(DATE_7_10, DATE_7_10, LocalTime.of(14, 0), LocalTime.of(17, 0),
                List.of(assign(CHAR_LEAD1, DM_A_ID), assign(CHAR_LEAD2, DM_B_ID)));
        req.setRowVersion(3);
        assertThatThrownBy(() -> scheduleService.update(500L, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.CONFLICT.getCode()));
        verify(scheduleMapper, never()).update(any(), any());
        verify(assignmentMapper, never()).insert(any(ScheduleCharacterAssignment.class));
    }

    private Schedule existingSchedule() {
        Schedule s = new Schedule();
        s.setScheduleId(500L);
        s.setStoreId(STORE_ID);
        s.setScriptId(SCRIPT_ID);
        s.setScheduleDate(DATE_7_10);
        s.setStartTime(LocalTime.of(14, 0));
        s.setEndDate(DATE_7_10);
        s.setEndTime(LocalTime.of(17, 0));
        s.setPlayerCount(6);
        s.setScriptNameSnapshot("X");
        s.setStatus(2);
        s.setRowVersion(0);
        s.setNightExtra(0);
        s.setIsNightShift(0);
        return s;
    }

    // ========== 辅助 ==========

    private List<DmSkill> bothLeadSkills() {
        return List.of(buildSkill(DM_A_ID, CHAR_LEAD1), buildSkill(DM_A_ID, CHAR_LEAD2),
                buildSkill(DM_B_ID, CHAR_LEAD1), buildSkill(DM_B_ID, CHAR_LEAD2));
    }

    private List<NightTierRow> nightTierRows() {
        return List.of(
                tierRow(1, 0, LocalTime.of(22, 0), 500, null),
                tierRow(2, 1, LocalTime.of(0, 0), 1000, null),
                tierRow(3, 1, LocalTime.of(2, 0), 1500, null));
    }

    private NightTierRow tierRow(int no, int offset, LocalTime time, int base, Integer override) {
        NightTierRow r = new NightTierRow();
        r.setTierNo(no);
        r.setDayOffset(offset);
        r.setStartTime(time);
        r.setBaseCents(base);
        r.setOverrideCents(override);
        r.setEffectiveCents(override != null ? override : base);
        return r;
    }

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
        dm.setJoinedAt(LocalDate.of(2026, 1, 1));
        return dm;
    }

    private DmSkill wholeBookSkill(Long dmId) {
        DmSkill s = new DmSkill();
        s.setSkillId(100L + dmId);
        s.setDmId(dmId);
        s.setSkillType(2);
        s.setRefId(SCRIPT_ID);
        s.setCharacterId(null);
        s.setProficiency(4);
        return s;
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
}
