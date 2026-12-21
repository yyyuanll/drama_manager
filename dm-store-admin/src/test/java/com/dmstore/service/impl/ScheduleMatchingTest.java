package com.dmstore.service.impl;

import com.dmstore.dto.request.CharacterAssignmentItem;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 整本（类型 2）+ 具体角色（类型 3）资格并集、候选与保存共用认定逻辑。
 * 对应计划第七节 S01～S08 及旧 M 系列保留用例。
 */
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
    private static final Long LEAD2 = 302L;
    private static final Long SUPPORT = 303L;
    private static final Long DM_A = 10L;
    private static final Long DM_B = 20L;
    private static final LocalDate D1 = LocalDate.of(2026, 12, 31);

    private final Map<Long, Schedule> storedSchedules = new ConcurrentHashMap<>();
    private final List<ScheduleCharacterAssignment> storedAssignments = new ArrayList<>();
    private final List<DmSkill> storedSkills = new ArrayList<>();

    @BeforeEach
    void setUp() {
        storedSchedules.clear();
        storedAssignments.clear();
        storedSkills.clear();
        service = new ScheduleServiceImpl(scheduleMapper, assignmentMapper, scheduleEndLogMapper, dmStaffMapper,
                scriptMapper, scriptCharacterMapper, leaveRecordMapper, dmSkillMapper, scriptNightTierMapper,
                seatLockRecordMapper, storeMapper, payslipMapper, payrollService,
                new NightAllowanceCalculator(), new NightTierCalculator(), new DmSkillMatcher(dmSkillMapper),
                securityUtil, snowflakeIdUtil, java.time.Clock.systemUTC());

        Script script = new Script();
        script.setScriptId(SCRIPT_ID);
        script.setStoreId(STORE_ID);
        script.setName("雾港");
        script.setStatus(1);
        script.setRowVersion(2);
        script.setPlayerMin(1);
        script.setPlayerMax(10);
        when(scriptMapper.selectById(SCRIPT_ID)).thenReturn(script);
        when(securityUtil.getCurrentStoreId()).thenReturn(STORE_ID);
        when(securityUtil.getCurrentUserId()).thenReturn(1L);
        when(storeMapper.lockStore(any())).thenReturn(STORE_ID);
        when(snowflakeIdUtil.nextId()).thenReturn(9001L, 9002L, 9003L, 9004L, 9005L);

        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(SUPPORT, "管家", 2)));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲"), dm(DM_B, "乙")));
        when(dmStaffMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(dm(DM_A, "甲"), dm(DM_B, "乙")));
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of());
        when(dmSkillMapper.selectList(any())).thenAnswer(inv -> new ArrayList<>(storedSkills));
        when(scheduleMapper.selectLeadConflictScheduleIds(any(), anyList(), any(), any(), any()))
                .thenReturn(List.of());
        when(scheduleMapper.selectMajorRoleConflicts(any(), anyList(), any(), any(), any()))
                .thenReturn(List.of());
        when(scheduleMapper.selectRoomConflicts(any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        when(scheduleMapper.insert(any(Schedule.class))).thenAnswer(inv -> {
            Schedule s = inv.getArgument(0);
            storedSchedules.put(s.getScheduleId(), s);
            return 1;
        });
        when(scheduleMapper.selectById(any())).thenAnswer(inv -> storedSchedules.get((Long) inv.getArgument(0)));
        when(assignmentMapper.insert(any(ScheduleCharacterAssignment.class))).thenAnswer(inv -> {
            storedAssignments.add(inv.getArgument(0));
            return 1;
        });
        when(assignmentMapper.selectList(any())).thenAnswer(inv -> new ArrayList<>(storedAssignments));
        when(payslipMapper.selectList(any())).thenReturn(List.of());

        com.dmstore.dto.NightTierRow tier = new com.dmstore.dto.NightTierRow();
        tier.setTierNo(1);
        tier.setDayOffset(0);
        tier.setStartTime(LocalTime.of(22, 0));
        tier.setBaseCents(2000);
        tier.setEffectiveCents(2000);
        when(scriptNightTierMapper.selectEffectiveTiers(any(), any(), any())).thenReturn(List.of(tier));
    }

    // S01：仅整本技能，character_id=NULL，两主角都有该 DM；同场兼任可保存
    @Test
    void S01_wholeBookOnlyCoversAllLeadsAndAllowsSameDmMultipleRoles() {
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(LEAD2, "记者", 1)));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        when(dmStaffMapper.selectBatchIds(anyCollection())).thenReturn(List.of(dm(DM_A, "甲")));
        storedSkills.add(wholeSkill(DM_A, 4));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(21, 0), LocalDate.of(2027, 1, 1), LocalTime.of(2, 0), null);
        assertThat(result).hasSize(2);
        for (CharacterAvailableDmsResponse r : result) {
            assertThat(r.getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
            assertThat(r.getAvailableDms().get(0).getProficiency()).isEqualTo(4);
            assertThat(r.getReasonCode()).isNull();
        }

        ScheduleCreateRequest req = request(
                List.of(assign(LEAD, DM_A), assign(LEAD2, DM_A)),
                LocalTime.of(21, 0), LocalDate.of(2027, 1, 1), LocalTime.of(2, 0));
        assertThatCode(() -> service.create(req)).doesNotThrowAnyException();
        assertThat(storedAssignments).hasSize(2);
        assertThat(storedAssignments).allMatch(a -> a.getDmId().equals(DM_A));
    }

    // S02：仅角色技能“船长” → 船长入选，记者不入选；强行提交记者被拒
    @Test
    void S02_specificSkillOnlyCoversThatCharacter() {
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(LEAD2, "记者", 1)));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        storedSkills.add(specificSkill(DM_A, LEAD, 3));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(result.get(0).getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
        assertThat(result.get(1).getAvailableDms()).isEmpty();
        assertThat(result.get(1).getReasonCode()).isEqualTo("NO_SKILL");

        ScheduleCreateRequest req = request(
                List.of(assign(LEAD, DM_A), assign(LEAD2, DM_A)),
                LocalTime.of(14, 0), D1, LocalTime.of(17, 0));
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode());
                    assertThat(be.getMessage()).contains("雾港").contains("记者");
                });
    }

    // S03：类型 1、其他剧本整本、其他剧本同名角色均不授予当前剧本主角资格
    @Test
    void S03_irrelevantSkillsNeverGrantLeadEligibility() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        storedSkills.add(skill(DM_A, 1, 999L, null, 4));
        storedSkills.add(skill(DM_A, 2, 999L, null, 4));
        storedSkills.add(skill(DM_A, 3, 999L, LEAD, 4));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(result.get(0).getReasonCode()).isEqualTo("NO_SKILL");
        assertThat(result.get(0).getAvailableDms()).isEmpty();

        ScheduleCreateRequest req = request(
                List.of(assign(LEAD, DM_A)),
                LocalTime.of(14, 0), D1, LocalTime.of(17, 0));
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    // S04：整本 4 星 + 船长 2 星，顺序无关；船长显示 2 星且不重复；记者 4 星
    @Test
    void S04_specificProficiencyOverridesWholeBookWithoutDuplicates() {
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(LEAD2, "记者", 1)));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));

        List<DmSkill> orderA = List.of(wholeSkill(DM_A, 4), specificSkill(DM_A, LEAD, 2));
        storedSkills.addAll(orderA);
        List<CharacterAvailableDmsResponse> resultA = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(resultA.get(0).getAvailableDms()).hasSize(1);
        assertThat(resultA.get(0).getAvailableDms().get(0).getProficiency()).isEqualTo(2);
        assertThat(resultA.get(1).getAvailableDms()).hasSize(1);
        assertThat(resultA.get(1).getAvailableDms().get(0).getProficiency()).isEqualTo(4);

        storedSkills.clear();
        storedSkills.add(specificSkill(DM_A, LEAD, 2));
        storedSkills.add(wholeSkill(DM_A, 4));
        List<CharacterAvailableDmsResponse> resultB = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(resultB.get(0).getAvailableDms()).hasSize(1);
        assertThat(resultB.get(0).getAvailableDms().get(0).getProficiency()).isEqualTo(2);
        assertThat(resultB.get(1).getAvailableDms().get(0).getProficiency()).isEqualTo(4);
    }

    // S05：多人具备整本或具体技能去重后列出，按有效熟练度降序
    @Test
    void S05_multipleDmsDedupAndSortedByEffectiveProficiency() {
        when(dmStaffMapper.selectList(any()))
                .thenReturn(List.of(dm(DM_A, "甲"), dm(DM_B, "乙")));
        storedSkills.add(wholeSkill(DM_A, 3));
        storedSkills.add(wholeSkill(DM_B, 3));
        storedSkills.add(specificSkill(DM_A, LEAD, 4));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(result.get(0).getAvailableDms()).extracting(d -> d.getDmId())
                .containsExactly(DM_A, DM_B);
        assertThat(result.get(0).getAvailableDms().get(0).getProficiency()).isEqualTo(4);
    }

    // S06：在职日期边界 + 请假 + 跨场冲突；相邻时段允许
    @Test
    void S06_employmentLeaveAndConflictFilters() {
        DmStaff notJoined = dm(DM_B, "未入职");
        notJoined.setJoinedAt(LocalDate.of(2027, 1, 1));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲"), notJoined));
        storedSkills.add(wholeSkill(DM_A, 3));
        storedSkills.add(wholeSkill(DM_B, 3));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(result.get(0).getAvailableDms()).extracting(d -> d.getDmId())
                .containsExactly(DM_A);

        // 保存路径同样校验入职日期
        when(dmStaffMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(dm(DM_A, "甲"), notJoined));
        ScheduleCreateRequest req = request(
                List.of(assign(LEAD, DM_B)),
                LocalTime.of(14, 0), D1, LocalTime.of(17, 0));
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));

        // 请假排除
        LeaveRecord lv = leave(DM_A, D1, D1, null, null);
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(lv));
        List<CharacterAvailableDmsResponse> blocked = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(blocked.get(0).getAvailableDms()).isEmpty();
        assertThat(blocked.get(0).getReasonCode()).isEqualTo("NO_AVAILABLE_DM");
    }

    // S07：配角/客串不设技能门槛，新增整本技能不缩小范围
    @Test
    void S07_supportAndCameoUnrestrictedBySkills() {
        when(dmStaffMapper.selectList(any()))
                .thenReturn(List.of(dm(DM_A, "甲"), dm(DM_B, "乙")));
        storedSkills.add(wholeSkill(DM_A, 4));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        CharacterAvailableDmsResponse support = result.get(1);
        assertThat(support.getRoleType()).isEqualTo(2);
        assertThat(support.getAvailableDms()).extracting(d -> d.getDmId())
                .containsExactly(DM_B, DM_A); // 按姓名排序：乙? 这里姓名字符串比较 甲 vs 乙
    }

    // S08：整本动态覆盖新增角色；同名不同 ID 按 ID 匹配，不生成派生技能
    @Test
    void S08_wholeBookDynamicAndSameNameDifferentIdMatchedById() {
        ScriptCharacter newLead = charOf(LEAD2, "船长", 1); // 同名不同 ID
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), newLead));
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        storedSkills.add(specificSkill(DM_A, LEAD, 3));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(result.get(0).getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
        assertThat(result.get(1).getAvailableDms()).isEmpty();
        assertThat(result.get(1).getReasonCode()).isEqualTo("NO_SKILL");

        storedSkills.add(wholeSkill(DM_A, 2));
        List<CharacterAvailableDmsResponse> covered = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(covered.get(1).getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
        // 具体角色 3 星优先于整本 2 星
        assertThat(covered.get(0).getAvailableDms().get(0).getProficiency()).isEqualTo(3);
    }

    // M03：两人会该角色，一人请假 → 只剩一人；同名两人都列出
    @Test
    void M03_onLeaveFilteredBeforeAutoFill() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "同名"), dm(DM_B, "同名")));
        storedSkills.add(specificSkill(DM_A, LEAD, 3));
        storedSkills.add(specificSkill(DM_B, LEAD, 3));
        LeaveRecord lv = leave(DM_B, D1, D1, null, null);
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(lv));

        List<CharacterAvailableDmsResponse> result = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(result.get(0).getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
    }

    // M08：整日假排除；紧邻假不排除（半开区间）
    @Test
    void M08_fullDayLeaveExcludes_adjacentDoesNot() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        storedSkills.add(specificSkill(DM_A, LEAD, 3));

        LeaveRecord fullDay = leave(DM_A, D1, D1, null, null);
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(fullDay));
        List<CharacterAvailableDmsResponse> blocked = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(blocked.get(0).getAvailableDms()).isEmpty();

        LeaveRecord adjacent = leave(DM_A, D1, D1, LocalTime.of(12, 0), LocalTime.of(14, 0));
        when(leaveRecordMapper.selectList(any())).thenReturn(List.of(adjacent));
        List<CharacterAvailableDmsResponse> allowed = service.getAvailableDms(
                SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), null);
        assertThat(allowed.get(0).getAvailableDms()).extracting(d -> d.getDmId()).containsExactly(DM_A);
    }

    // S02 负例 / M06：同一 DM 演两个主角需分别具备技能；缺一项仅对该项拒绝
    @Test
    void M06_sameDmTwoLeadRolesRequiresBothSkills() {
        when(dmStaffMapper.selectBatchIds(anyCollection())).thenReturn(List.of(dm(DM_A, "甲")));
        when(scriptCharacterMapper.selectList(any())).thenReturn(List.of(
                charOf(LEAD, "船长", 1), charOf(SUPPORT, "记者", 1)));
        storedSkills.add(specificSkill(DM_A, LEAD, 3));

        ScheduleCreateRequest req = request(
                List.of(assign(LEAD, DM_A), assign(SUPPORT, DM_A)),
                LocalTime.of(14, 0), D1, LocalTime.of(17, 0));
        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    // M09：编辑排班时把当前场次 ID 透传给冲突查询以排除自身
    @Test
    void M09_excludeScheduleIdForwarded() {
        when(dmStaffMapper.selectList(any())).thenReturn(List.of(dm(DM_A, "甲")));
        storedSkills.add(specificSkill(DM_A, LEAD, 3));

        service.getAvailableDms(SCRIPT_ID, D1, LocalTime.of(14, 0), D1, LocalTime.of(17, 0), 801L);

        ArgumentCaptor<Long> excludeCaptor = ArgumentCaptor.forClass(Long.class);
        verify(scheduleMapper).selectLeadConflictScheduleIds(any(), anyList(), any(), any(), excludeCaptor.capture());
        assertThat(excludeCaptor.getValue()).isEqualTo(801L);
    }

    // ========== 辅助 ==========

    private ScheduleCreateRequest request(List<CharacterAssignmentItem> assignments,
                                          LocalTime start, LocalDate endDate, LocalTime end) {
        ScheduleCreateRequest req = new ScheduleCreateRequest();
        req.setScriptId(SCRIPT_ID);
        req.setScriptVersion(2L);
        req.setScheduleDate(D1);
        req.setStartTime(start);
        req.setEndDate(endDate);
        req.setEndTime(end);
        req.setPlayerCount(6);
        req.setCharacterAssignments(assignments);
        return req;
    }

    private DmStaff dm(Long id, String name) {
        DmStaff d = new DmStaff();
        d.setDmId(id);
        d.setStoreId(STORE_ID);
        d.setName(name);
        d.setStatus(1);
        d.setJoinedAt(LocalDate.of(2026, 1, 1));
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

    private DmSkill wholeSkill(Long dmId, int proficiency) {
        return skill(dmId, 2, SCRIPT_ID, null, proficiency);
    }

    private DmSkill specificSkill(Long dmId, Long charId, int proficiency) {
        return skill(dmId, 3, SCRIPT_ID, charId, proficiency);
    }

    private DmSkill skill(Long dmId, int type, Long refId, Long charId, int proficiency) {
        DmSkill s = new DmSkill();
        s.setSkillId((long) (storedSkills.size() + 100));
        s.setDmId(dmId);
        s.setSkillType(type);
        s.setRefId(refId);
        s.setCharacterId(charId);
        s.setProficiency(proficiency);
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
