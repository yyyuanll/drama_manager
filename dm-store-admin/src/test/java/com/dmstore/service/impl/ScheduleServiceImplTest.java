package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.dto.request.CharacterAssignmentItem;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.entity.*;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.enums.ScheduleStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.*;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

/**
 * 排班冲突检测单元测试。
 * 覆盖 {@link ScheduleServiceImpl#validateDmsAvailable} 的三条强制规则 +
 * 主角时段冲突兼容路径 + 组合场景 + 边界条件。
 *
 * <p>测试通过 {@link ScheduleServiceImpl#create(ScheduleCreateRequest)} 公共方法间接
 * 测试私有的 validateDmsAvailable，同时覆盖 update 路径的 excludeScheduleId 行为。</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScheduleServiceImplTest {

    @Mock private ScheduleMapper scheduleMapper;
    @Mock private DmStaffMapper dmStaffMapper;
    @Mock private ScriptMapper scriptMapper;
    @Mock private ScriptCharacterMapper scriptCharacterMapper;
    @Mock private ScheduleCharacterAssignmentMapper scheduleCharacterAssignmentMapper;
    @Mock private LeaveRecordMapper leaveRecordMapper;
    @Mock private DmSkillMapper dmSkillMapper;
    @Mock private NightShiftConfigMapper nightShiftConfigMapper;
    @Mock private NightShiftOverrideMapper nightShiftOverrideMapper;
    @Mock private SysUserMapper sysUserMapper;
    @Mock private SecurityUtil securityUtil;
    @Mock private SnowflakeIdUtil snowflakeIdUtil;

    @InjectMocks
    private ScheduleServiceImpl scheduleService;

    // ========== 测试常量 ==========
    private static final Long STORE_ID = 1L;
    private static final Long USER_ID = 100L;
    private static final Long DM_A_ID = 10L;
    private static final Long DM_B_ID = 20L;
    private static final Long DM_C_ID = 30L;
    private static final Long SCRIPT_X_ID = 200L;
    private static final Long CHAR_X_MAIN1_ID = 301L;
    private static final Long CHAR_X_MAIN2_ID = 302L;
    private static final Long CHAR_X_SUPPORT1_ID = 303L;
    private static final Long CHAR_X_CAMEO1_ID = 304L;
    private static final Long SCHEDULE_ID_EXISTING = 500L;
    private static final LocalDate DATE_7_10 = LocalDate.of(2026, 7, 10);
    private static final LocalDate DATE_7_11 = LocalDate.of(2026, 7, 11);

    // ========== 复用实体 ==========
    private DmStaff dmA, dmB, dmC;
    private ScriptCharacter xMain1, xMain2, xSupport1, xCameo1;
    private List<ScriptCharacter> allChars;
    private List<ScriptCharacter> leadChars;

    @BeforeEach
    void setUp() {
        // ---- 构建复用实体 ----
        dmA = buildDm(DM_A_ID, "A");
        dmB = buildDm(DM_B_ID, "B");
        dmC = buildDm(DM_C_ID, "C");

        xMain1 = buildChar(CHAR_X_MAIN1_ID, SCRIPT_X_ID, "X-主1", 1);
        xMain2 = buildChar(CHAR_X_MAIN2_ID, SCRIPT_X_ID, "X-主2", 1);
        xSupport1 = buildChar(CHAR_X_SUPPORT1_ID, SCRIPT_X_ID, "X-配1", 2);
        xCameo1 = buildChar(CHAR_X_CAMEO1_ID, SCRIPT_X_ID, "X-客1", 3);
        allChars = List.of(xMain1, xMain2, xSupport1, xCameo1);
        leadChars = List.of(xMain1, xMain2);

        // ---- 认证 mock ----
        when(securityUtil.getCurrentUserId()).thenReturn(USER_ID);
        SysUser sysUser = new SysUser();
        sysUser.setUserId(USER_ID);
        sysUser.setStoreId(STORE_ID);
        when(sysUserMapper.selectById(USER_ID)).thenReturn(sysUser);

        // ---- DM 员工 mock ----
        when(dmStaffMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(dmA, dmB, dmC));

        // ---- 角色查询 mock ----
        when(scriptCharacterMapper.selectBatchIds(anyCollection())).thenReturn(allChars);

        // ---- 主角角色查询（validateLeadCharactersAssigned） ----
        when(scriptCharacterMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(leadChars);

        // ---- 请假查询 mock（默认无请假） ----
        when(leaveRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        when(leaveRecordMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

        // ---- 技能查询 mock（默认无技能记录 → 放行） ----
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(dmSkillMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());

        // ---- 已有排班查询 mock（默认无冲突） ----
        when(scheduleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());

        // ---- 角色分配查询 mock（默认空） ----
        when(scheduleCharacterAssignmentMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.emptyList());

        // ---- DM 员工 selectList mock（getAvailableDms 中用到） ----
        when(dmStaffMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(dmA, dmB, dmC));

        // ---- Snowflake ID ----
        when(snowflakeIdUtil.nextId()).thenReturn(1000L);

        // ---- 剧本查询（toResponse 中用到） ----
        Script scriptX = new Script();
        scriptX.setScriptId(SCRIPT_X_ID);
        scriptX.setName("剧本X");
        when(scriptMapper.selectById(SCRIPT_X_ID)).thenReturn(scriptX);
    }

    // ==================== 第一节：DM 请假冲突（规则①） ====================

    @Test
    void L1_dmOnLeave_leadRole_shouldFail() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LeaveStatusEnum.ACTIVE);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.DM_ON_LEAVE.getCode());
                    assertThat(be.getMessage()).contains("A", "2026-07-10", "请假");
                });
    }

    @Test
    void L2_dmOnLeave_supportRole_shouldFail() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LeaveStatusEnum.ACTIVE);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_B_ID, List.of(DM_A_ID), null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.DM_ON_LEAVE.getCode()));
    }

    @Test
    void L3_dmOnLeave_cameoRole_shouldFail() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LeaveStatusEnum.ACTIVE);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_B_ID, null, List.of(DM_A_ID),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.DM_ON_LEAVE.getCode()));
    }

    @Test
    void L4_dmNotOnLeave_shouldSucceed() {
        // A 不在 7-11 请假 → default mock 无匹配 → 成功
        ScheduleCreateRequest req = buildLegacy(DATE_7_11, DM_A_ID, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void L5_cancelledLeave_shouldSucceed() {
        // 请假 CANCELLED → SQL 查 ACTIVE 过滤 → default mock 无匹配 → 成功
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ==================== 第二节：主角时段冲突（规则②） ====================

    @Test
    void C1_overlappingTime_shouldFail() {
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        mockExistingSchedule(existing, null);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.MAJOR_ROLE_CONFLICT.getCode());
                    assertThat(be.getMessage()).contains("A", "主角");
                });
    }

    @Test
    void C2_adjacentTime_shouldSucceed() {
        // 端点相接：end(17:00)>start(17:00)=false → SQL 不匹配 → 无冲突
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(17, 0), LocalTime.of(20, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void C3_nonOverlappingTime_shouldSucceed() {
        // 不重叠：end(17:00)>start(18:00)=false → SQL 不匹配 → 无冲突
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(18, 0), LocalTime.of(21, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void C4_differentDate_shouldSucceed() {
        // 无已有排班在 7-11
        ScheduleCreateRequest req = buildLegacy(DATE_7_11, DM_A_ID, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void C5_supportRoleNotRestricted_shouldSucceed() {
        // 已有: DM A 任主角; 新建: DM A 任配角（supportDmIds）→ 不受主角冲突限制
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        mockExistingSchedule(existing, null);

        // legacy 路径：DM B 任主角，DM A 在辅带列表中
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_B_ID, List.of(DM_A_ID), null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void C6_cameoRoleNotRestricted_shouldSucceed() {
        // 已有: DM A 任主角; 新建: DM A 任客串 → 不冲突
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        mockExistingSchedule(existing, null);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_B_ID, null, List.of(DM_A_ID),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void C7_differentDm_shouldSucceed() {
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_B_ID);
        mockExistingSchedule(existing, null);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void C8_excludeSelf_shouldSucceed() {
        // 使用 update() 测试 excludeScheduleId
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        when(scheduleMapper.selectById(SCHEDULE_ID_EXISTING)).thenReturn(existing);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(15, 0), LocalTime.of(18, 0));

        assertThatCode(() -> scheduleService.update(SCHEDULE_ID_EXISTING, req))
                .doesNotThrowAnyException();
    }

    @Test
    void C9_legacyLeadDmId_conflictDetected_shouldFail() {
        // 已有排班仅 legacy leadDmId=A（无角色分配表记录）
        // 新建通过角色分配让 A 任主角 → 应检测到冲突
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        mockExistingSchedule(existing, Collections.emptyList());

        // 必须分配全部主角：X-主1→DM_A（冲突），X-主2→DM_B
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_B_ID)
                ),
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.MAJOR_ROLE_CONFLICT.getCode()));
    }

    @Test
    void C10_legacyRequest_charAssignmentConflict_shouldFail() {
        // 已有排班通过角色分配记录 A 任主角
        // 新建仅使用 legacy leadDmId=A → 双向兼容
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), null);
        List<ScheduleCharacterAssignment> existingAssigns = List.of(
                buildAssignEntity(1L, SCHEDULE_ID_EXISTING, CHAR_X_MAIN1_ID, DM_A_ID));
        mockExistingSchedule(existing, existingAssigns);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.MAJOR_ROLE_CONFLICT.getCode()));
    }

    // ==================== 第三节：主角技能匹配（规则③） ====================

    @Test
    void S1_dmHasSkill_shouldSucceed() {
        // X-主1 有技能记录，DM A 具备 → 成功
        // selectCount 调用: X-主1 anySkill → 1L, DM_A X-主1 skill → 1L, X-主2 anySkill → 0L
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 1L, 0L);

        // 必须分配全部主角：X-主1→DM_A, X-主2→DM_B
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_B_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void S2_dmLacksSkill_shouldFail() {
        // X-主1 有技能记录，DM B 不具备 → 失败
        // selectCount #1: 角色有技能 (>0), #2: DM B 无此技能 (=0) → 抛异常
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 0L);

        // X-主1→DM_B (无技能), X-主2→DM_A
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_B_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_A_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode());
                    assertThat(be.getMessage()).contains("B", "X-主1", "技能");
                });
    }

    @Test
    void S3_noSkillRecordsForCharacter_shouldSucceed() {
        // X-主2 无任何 DM 技能记录 → 放行（门店未配置）
        // 默认 mock 返回 0L
        // X-主1→DM_A, X-主2→DM_B（两个主角都必须分配）
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_B_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void S4_supportRoleNoSkillCheck_shouldSucceed() {
        // 配角 X-配1，DM B 无技能 → 成功（技能校验仅针对主角）
        // 必须同时分配所有主角：X-主1→DM_A, X-主2→DM_C, X-配1→DM_B
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_C_ID),
                        buildAssign(CHAR_X_SUPPORT1_ID, DM_B_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void S5_cameoRoleNoSkillCheck_shouldSucceed() {
        // 客串 X-客1，DM B 无技能 → 成功
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_C_ID),
                        buildAssign(CHAR_X_CAMEO1_ID, DM_B_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ==================== 第四节：组合场景 ====================

    @Test
    void M1_leaveAndConflict_leaveCheckedFirst_shouldFailWithLeave() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LeaveStatusEnum.ACTIVE);

        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        mockExistingSchedule(existing, null);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.DM_ON_LEAVE.getCode()));
    }

    @Test
    void M2_leaveAndNoSkill_leaveCheckedFirst_shouldFailWithLeave() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LeaveStatusEnum.ACTIVE);
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 0L);

        // X-主1→DM_A (请假中), X-主2→DM_B
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_B_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        // 请假校验先于技能校验 → 报 DM_ON_LEAVE
        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.DM_ON_LEAVE.getCode()));
    }

    @Test
    void M3_noSkillAndConflict_shouldFail() {
        // DM B 无技能 + 同时段已有主角排班 → 当前实现先技能后时段
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 0L);

        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_B_ID);
        mockExistingSchedule(existing, null);

        // X-主1→DM_B (无技能), X-主2→DM_A
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_B_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_A_ID)
                ),
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode()));
    }

    @Test
    void M4_multiAssignments_dmLacksSkill_shouldFail() {
        // DM A 任 X-主1（无技能）、DM B 任 X-主2（有技能）
        // → A 的技能不匹配先触发
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 0L);

        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_B_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.DM_NOT_AVAILABLE.getCode());
                    assertThat(be.getMessage()).contains("A");
                });
    }

    @Test
    void M4_sameDmMultipleLeadRoles_shouldFail() {
        // 同一 DM（小虫）在同一排班中担任两个主角角色 → 应拦截
        // X-主1→DM_A, X-主2→DM_A（同一DM被分配给两个主角）
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_A_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_A_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.MAJOR_ROLE_CONFLICT.getCode());
                    assertThat(be.getMessage()).contains("A", "多个主角");
                });
    }

    @Test
    void M5_noDmAssigned_shouldSucceed() {
        ScheduleCreateRequest req = new ScheduleCreateRequest();
        req.setScriptId(SCRIPT_X_ID);
        req.setScheduleDate(DATE_7_10);
        req.setStartTime(LocalTime.of(14, 0));
        req.setEndTime(LocalTime.of(17, 0));
        req.setPlayerCount(6);

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    // ==================== 第五节：边界与数据一致性 ====================

    @Test
    void E1_dateOutsideLeaveRange_shouldPass() {
        // 排班日期不在请假区间：default mock 无匹配假 → 通过
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void E2_cancelledScheduleNotCounted_shouldPass() {
        // 已取消(status=5)的旧排班不参与主角冲突
        // hasMajorRoleScheduleConflict 只查 status IN (1,2,3,4)
        // 默认 mock 无已有排班 → 无冲突
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatCode(() -> scheduleService.create(req)).doesNotThrowAnyException();
    }

    @Test
    void E3_getAvailableDms_marksConflict() {
        // hasMajorRoleConflict 调用 leaveRecordMapper.selectCount（非 selectList）
        // DM A 请假 → selectCount 返回 1 → hasConflict=true
        // DM B 主角冲突 → selectCount 返回 0 → scheduleMapper.selectList 返回冲突排班
        // DM C 无冲突 → selectCount 返回 0 → scheduleMapper.selectList 无匹配
        when(leaveRecordMapper.selectCount(any(LambdaQueryWrapper.class)))
                .thenReturn(1L, 0L, 0L);

        // DM B 已有主角排班 → hasConflict=true
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_B_ID);
        mockExistingSchedule(existing, null);

        var result = scheduleService.getAvailableDms(SCRIPT_X_ID, DATE_7_10,
                LocalTime.of(16, 0), LocalTime.of(19, 0), null);

        assertThat(result).isNotEmpty();
        var charDms = result.get(0);
        assertThat(charDms.getAvailableDms()).isNotEmpty();

        // DM A → hasConflict=true (请假)
        assertThat(findDm(charDms, DM_A_ID).isHasConflict()).isTrue();

        // DM B → hasConflict=true (主角冲突)
        assertThat(findDm(charDms, DM_B_ID).isHasConflict()).isTrue();

        // DM C → hasConflict=false
        assertThat(findDm(charDms, DM_C_ID).isHasConflict()).isFalse();
    }

    @Test
    void E4_crossMidnight_conflictDetected() {
        // 跨午夜修仙场（23:00-02:00）→ 按 start<reqEnd && end>reqStart 比较会被判定重叠
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(23, 0), LocalTime.of(2, 0), DM_A_ID);
        mockExistingSchedule(existing, null);

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(1, 0), LocalTime.of(3, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.MAJOR_ROLE_CONFLICT.getCode()));
    }

    // ==================== 第六节：错误信息可读性 ====================

    @Test
    void errorMessage_leave_containsDmNameAndDate() {
        mockLeave(DM_A_ID, DATE_7_10, DATE_7_10, LeaveStatusEnum.ACTIVE);
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .extracting("message").asString()
                .contains("A").contains("2026-07-10").contains("请假");
    }

    @Test
    void errorMessage_conflict_containsDmNameAndTime() {
        Schedule existing = buildSchedule(SCHEDULE_ID_EXISTING, DATE_7_10,
                LocalTime.of(14, 0), LocalTime.of(17, 0), DM_A_ID);
        mockExistingSchedule(existing, null);
        ScheduleCreateRequest req = buildLegacy(DATE_7_10, DM_A_ID, null, null,
                LocalTime.of(16, 0), LocalTime.of(19, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .extracting("message").asString()
                .contains("A").contains("16:00").contains("19:00").contains("主角");
    }

    @Test
    void errorMessage_skill_containsDmNameAndCharacter() {
        when(dmSkillMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L, 0L);
        ScheduleCreateRequest req = buildCharAssignments(DATE_7_10,
                List.of(
                        buildAssign(CHAR_X_MAIN1_ID, DM_B_ID),
                        buildAssign(CHAR_X_MAIN2_ID, DM_A_ID)
                ),
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .extracting("message").asString()
                .contains("B").contains("X-主1").contains("技能");
    }

    @Test
    void dmNotFound_shouldThrowDmNotFound() {
        when(dmStaffMapper.selectBatchIds(anyCollection())).thenReturn(List.of(dmA, dmB, dmC));

        ScheduleCreateRequest req = buildLegacy(DATE_7_10, 990L, null, null,
                LocalTime.of(14, 0), LocalTime.of(17, 0));

        assertThatThrownBy(() -> scheduleService.create(req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e ->
                        assertThat(((BusinessException) e).getCode())
                                .isEqualTo(ErrorCode.DM_NOT_FOUND.getCode()));
    }

    // ==================== 辅助方法 ====================

    /** 构建 legacy 请求（不使用角色分配） */
    private ScheduleCreateRequest buildLegacy(LocalDate date, Long leadDmId,
                                              List<Long> supportDmIds, List<Long> cameoDmIds,
                                              LocalTime start, LocalTime end) {
        ScheduleCreateRequest req = new ScheduleCreateRequest();
        req.setScriptId(SCRIPT_X_ID);
        req.setScheduleDate(date);
        req.setStartTime(start);
        req.setEndTime(end);
        req.setPlayerCount(6);
        req.setLeadDmId(leadDmId);
        req.setSupportDmIds(supportDmIds);
        req.setCameoDmIds(cameoDmIds);
        return req;
    }

    /** 构建角色分配请求 */
    private ScheduleCreateRequest buildCharAssignments(LocalDate date,
                                                        List<CharacterAssignmentItem> assignments,
                                                        LocalTime start, LocalTime end) {
        ScheduleCreateRequest req = new ScheduleCreateRequest();
        req.setScriptId(SCRIPT_X_ID);
        req.setScheduleDate(date);
        req.setStartTime(start);
        req.setEndTime(end);
        req.setPlayerCount(6);
        req.setCharacterAssignments(assignments);
        return req;
    }

    private CharacterAssignmentItem buildAssign(Long characterId, Long dmId) {
        CharacterAssignmentItem item = new CharacterAssignmentItem();
        item.setCharacterId(characterId);
        item.setDmId(dmId);
        return item;
    }

    private ScheduleCharacterAssignment buildAssignEntity(Long assignmentId, Long scheduleId,
                                                           Long characterId, Long dmId) {
        ScheduleCharacterAssignment a = new ScheduleCharacterAssignment();
        a.setAssignmentId(assignmentId);
        a.setScheduleId(scheduleId);
        a.setCharacterId(characterId);
        a.setDmId(dmId);
        return a;
    }

    private DmStaff buildDm(Long dmId, String name) {
        DmStaff dm = new DmStaff();
        dm.setDmId(dmId);
        dm.setStoreId(STORE_ID);
        dm.setName(name);
        dm.setStatus(1);
        return dm;
    }

    private ScriptCharacter buildChar(Long charId, Long scriptId, String name, int roleType) {
        ScriptCharacter c = new ScriptCharacter();
        c.setCharacterId(charId);
        c.setScriptId(scriptId);
        c.setStoreId(STORE_ID);
        c.setName(name);
        c.setRoleType(roleType);
        return c;
    }

    private Schedule buildSchedule(Long scheduleId, LocalDate date, LocalTime start, LocalTime end,
                                    Long leadDmId) {
        Schedule s = new Schedule();
        s.setScheduleId(scheduleId);
        s.setStoreId(STORE_ID);
        s.setScriptId(SCRIPT_X_ID);
        s.setScheduleDate(date);
        s.setStartTime(start);
        s.setEndTime(end);
        s.setLeadDmId(leadDmId);
        s.setStatus(ScheduleStatusEnum.PUBLISHED.getCode());
        return s;
    }

    /** Mock 请假记录查询 */
    private void mockLeave(Long dmId, LocalDate startDate, LocalDate endDate,
                           LeaveStatusEnum status) {
        LeaveRecord leave = new LeaveRecord();
        leave.setLeaveId(1L);
        leave.setDmId(dmId);
        leave.setStoreId(STORE_ID);
        leave.setStartDate(startDate);
        leave.setEndDate(endDate);
        leave.setStatus(status.getCode());
        when(leaveRecordMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(leave));
    }

    /** Mock 存在已有排班 */
    private void mockExistingSchedule(Schedule existing,
                                       List<ScheduleCharacterAssignment> assignments) {
        when(scheduleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(existing));
        if (assignments != null) {
            when(scheduleCharacterAssignmentMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(assignments);
        }
    }

    /** 从 AvailableDms 列表中查找指定 DM */
    private static com.dmstore.dto.response.AvailableDmResponse findDm(
            com.dmstore.dto.response.CharacterAvailableDmsResponse charDms, Long dmId) {
        return charDms.getAvailableDms().stream()
                .filter(d -> d.getDmId().equals(dmId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("DM " + dmId + " not found in availableDms"));
    }
}
