package com.dmstore.service.impl;

import com.dmstore.dto.request.CharacterAssignmentItem;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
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
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.service.support.NightTierCalculator;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScheduleMatchingTest {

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

    private ScheduleServiceImpl service;

    private static final Long STORE_ID = 1L;
    private static final Long SCRIPT_ID = 200L;
    private static final Long LEAD = 301L;
    private static final Long SUPPORT = 303L;
    private static final Long DM_A = 10L;
    private static final Long DM_B = 20L;
    private static final LocalDate D1 = LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {
        service = new ScheduleServiceImpl(scheduleMapper, assignmentMapper, scheduleEndLogMapper, dmStaffMapper,
                scriptMapper, scriptCharacterMapper, leaveRecordMapper, dmSkillMapper, scriptNightTierMapper,
                seatLockRecordMapper, storeMapper, payslipMapper, payrollService,
                new NightAllowanceCalculator(), new NightTierCalculator(), securityUtil, snowflakeIdUtil,
                java.time.Clock.systemUTC());

        Script script = new Script();
        script.setScriptId(SCRIPT_ID);
        script.setStoreId(STORE_ID);
        script.setStatus(1);
        script.setRowVersion(2);
        script.setPlayerMin(1);
        script.setPlayerMax(10);
        when(scriptMapper.selectById(SCRIPT_ID)).thenReturn(script);
        when(securityUtil.getCurrentStoreId()).thenReturn(STORE_ID);
        when(storeMapper.lockStore(any())).thenReturn(STORE_ID);

        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(SUPPORT, "管家", 2)));
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of());
        when(scheduleMapper.selectLeadConflictScheduleIds(any(), anyList(), any(), any(), any()))
                .thenReturn(List.of());
        com.dmstore.dto.NightTierRow tier = new com.dmstore.dto.NightTierRow();
        tier.setTierNo(1);
        tier.setDayOffset(0);
        tier.setStartTime(LocalTime.of(22, 0));
        tier.setBaseCents(2000);
        tier.setEffectiveCents(2000);
        when(scriptNightTierMapper.selectEffectiveTiers(any(), any(), any())).thenReturn(List.of(tier));
    }

    // M02：类型 2（整本）技能不算主角资格；同名跨本技能不算
    @Test
    void M02_type2SkillNotCountedAsLeadSkill() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        DmSkill type2 = new DmSkill();
        type2.setSkillId(1L);
        type2.setDmId(DM_A);
        type2.setSkillType(2);
        type2.setRefId(SCRIPT_ID);
        type2.setCharacterId(null);
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(type2));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(21, 0), LocalDate.of(2027, 1, 1), LocalTime.of(2, 0), null);
        CharacterAvailableDmsResponse lead = result.get(0);
        assertThat(lead.getReasonCode()).isEqualTo("NO_SKILL");
        assertThat(lead.getAvailableDms()).isEmpty();
    }

    // M03：两人会该角色，一人请假 → 只剩一人；同名两人都列出
    @Test
    void M03_onLeaveFilteredBeforeAutoFill() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "同名"), dm(DM_B, "同名")));
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(skill(DM_A, LEAD), skill(DM_B, LEAD)));
        LeaveRecord lv = new LeaveRecord();
        lv.setLeaveId(1L);
        lv.setDmId(DM_B);
        lv.setStoreId(STORE_ID);
        lv.setStartDate(D1);
        lv.setEndDate(D1);
        lv.setStatus(LeaveStatusEnum.ACTIVE.getCode());
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(lv));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        CharacterAvailableDmsResponse lead = result.get(0);
        assertThat(lead.getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
    }

    // M08：整日假排除；紧邻假不排除（半开区间）
    @Test
    void M08_fullDayLeaveExcludes_adjacentDoesNot() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(skill(DM_A, LEAD)));

        // 整日假 12-31 全天
        LeaveRecord fullDay = leave(DM_A, D1, D1, null, null);
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(fullDay));
        List<CharacterAvailableDmsResponse> blocked = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(blocked.get(0).getAvailableDms()).isEmpty();

        // 紧邻：请假 12:00~14:00，排班 14:00~17:00 → 不重叠
        LeaveRecord adjacent = leave(DM_A, D1, D1, LocalTime.of(12, 0), LocalTime.of(14, 0));
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(adjacent));
        List<CharacterAvailableDmsResponse> allowed = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(allowed.get(0).getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
    }

    // M06：同一 DM 演两个主角需分别具备技能；缺一项仅对该项拒绝
    @Test
    void M06_sameDmTwoLeadRolesRequiresBothSkills() {
        when(dmStaffMapper.selectBatchIds(anyCollection())).thenReturn(List.of(dm(DM_A, "甲")));
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(SUPPORT, "记者", 1)));
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(skill(DM_A, LEAD)));

        ScheduleCreateRequest req = new ScheduleCreateRequest();
        req.setScriptId(SCRIPT_ID);
        req.setScriptVersion(2L);
        req.setScheduleDate(D1);
        req.setStartTime(LocalTime.of(14, 0));
        req.setEndDate(D1);
        req.setEndTime(LocalTime.of(17, 0));
        req.setPlayerCount(6);
        req.setCharacterAssignments(List.of(assign(LEAD, DM_A), assign(SUPPORT, DM_A)));

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    // M09：编辑排班时把当前场次 ID 透传给冲突查询以排除自身
    @Test
    void M09_excludeScheduleIdForwarded() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        when(dmSkillMapper.selectList(any())).thenReturn(List.of(skill(DM_A, LEAD)));

        service.getAvailableDms(SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), 801L);

        ArgumentCaptor<Long> excludeCaptor = ArgumentCaptor.forClass(Long.class);
        verify(scheduleMapper).selectLeadConflictScheduleIds(any(), anyList(), any(), any(), excludeCaptor.capture());
        assertThat(excludeCaptor.getValue()).isEqualTo(801L);
    }

    // ========== 辅助 ==========

    private DmStaff dm(Long id, String name) {
        DmStaff d = new DmStaff();
        d.setDmId(id);
        d.setStoreId(STORE_ID);
        d.setName(name);
        d.setStatus(1);
        return d;
    }

    private ScriptCharacter charOf(Long id, String name, int roleType) {
        ScriptCharacter c = new ScriptCharacter();
        c.setCharacterId(id);
        c.setScriptId(SCRIPT_ID);
        c.setStoreId(STORE_ID);
        c.setName(name);
        c.setRoleType(roleType);
        c.setRolePayCents(10000);
        c.setNightEligible(true);
        return c;
    }

    private DmSkill skill(Long dmId, Long charId) {
        DmSkill s = new DmSkill();
        s.setSkillId(1L);
        s.setDmId(dmId);
        s.setSkillType(3);
        s.setRefId(SCRIPT_ID);
        s.setCharacterId(charId);
        s.setProficiency(3);
        return s;
    }

    private LeaveRecord leave(Long dmId, LocalDate start, LocalDate end, LocalTime st, LocalTime et) {
        LeaveRecord lv = new LeaveRecord();
        lv.setLeaveId(1L);
        lv.setDmId(dmId);
        lv.setStoreId(STORE_ID);
        lv.setStartDate(start);
        lv.setEndDate(end);
        lv.setStartTime(st);
        lv.setEndTime(et);
        lv.setStatus(LeaveStatusEnum.ACTIVE.getCode());
        return lv;
    }

    private CharacterAssignmentItem assign(Long charId, Long dmId) {
        CharacterAssignmentItem item = new CharacterAssignmentItem();
        item.setCharacterId(charId);
        item.setDmId(dmId);
        return item;
    }
}
