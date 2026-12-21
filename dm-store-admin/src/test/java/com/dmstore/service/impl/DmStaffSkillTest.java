package com.dmstore.service.impl;

import com.dmstore.dto.request.DmSkillBatchItem;
import com.dmstore.dto.request.DmSkillBatchRequest;
import com.dmstore.dto.request.DmSkillRequest;
import com.dmstore.dto.request.DmStaffCreateRequest;
import com.dmstore.dto.request.ScriptSkillGroupRequest;
import com.dmstore.dto.response.DmSkillResponse;
import com.dmstore.dto.response.DmStaffDetailResponse;
import com.dmstore.dto.ScheduleAssignmentRow;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.support.DmSkillMatcher;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DmStaffSkillTest {

    @BeforeAll
    static void initMybatisTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "test");
        TableInfoHelper.initTableInfo(assistant, DmStaff.class);
        TableInfoHelper.initTableInfo(assistant, DmSkill.class);
        TableInfoHelper.initTableInfo(assistant, Script.class);
        TableInfoHelper.initTableInfo(assistant, ScriptCharacter.class);
    }

    @Mock private DmStaffMapper dmStaffMapper;
    @Mock private DmSkillMapper dmSkillMapper;
    @Mock private ScriptMapper scriptMapper;
    @Mock private ScriptCharacterMapper scriptCharacterMapper;
    @Mock private ScheduleMapper scheduleMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private SecurityUtil securityUtil;
    @Mock private SnowflakeIdUtil snowflakeIdUtil;

    private DmStaffServiceImpl service;

    private static final Long STORE_ID = 1L;
    private static final Long DM_ID = 301L;
    private static final Long SCRIPT_A = 901L;
    private static final Long SCRIPT_B = 902L;
    private static final Long CHAR_A1 = 101L;
    private static final Long CHAR_A2 = 102L;
    private static final Long CHAR_B1 = 201L;

    private DmStaff staff;
    private final AtomicLong idSeq = new AtomicLong(5000);
    private final List<DmSkill> storedSkills = new ArrayList<>();

    @BeforeEach
    void setUp() {
        service = new DmStaffServiceImpl(dmStaffMapper, dmSkillMapper, scriptMapper, scriptCharacterMapper,
                scheduleMapper, storeMapper, new DmSkillMatcher(dmSkillMapper), securityUtil, snowflakeIdUtil);

        staff = new DmStaff();
        staff.setDmId(DM_ID);
        staff.setStoreId(STORE_ID);
        staff.setName("甲");
        staff.setEmploymentType(1);
        staff.setStatus(1);
        staff.setRowVersion(0);
        staff.setDailyBasePay(0);
        staff.setHourlyBasePay(0);
        staff.setDefaultLeadPay(0);
        staff.setDefaultSupportPay(0);
        staff.setDefaultCameoPay(0);
        staff.setSeniorityMonths(0);
        staff.setSeniorityBonus(0);

        when(securityUtil.getCurrentStoreId()).thenReturn(STORE_ID);
        when(storeMapper.lockStore(any())).thenReturn(STORE_ID);
        when(snowflakeIdUtil.nextId()).thenAnswer(inv -> idSeq.incrementAndGet());

        when(dmStaffMapper.selectById(DM_ID)).thenReturn(staff);
        when(dmStaffMapper.lockById(STORE_ID, DM_ID)).thenReturn(staff);

        Script scriptA = script(SCRIPT_A, "雾港", 1);
        Script scriptB = script(SCRIPT_B, "林间", 1);
        when(scriptMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(scriptA, scriptB));
        when(scriptMapper.selectById(SCRIPT_A)).thenReturn(scriptA);
        when(scriptMapper.selectById(SCRIPT_B)).thenReturn(scriptB);
        ScriptCharacter charA1 = charOf(CHAR_A1, SCRIPT_A, "船长", 1);
        ScriptCharacter charA2 = charOf(CHAR_A2, SCRIPT_A, "记者", 1);
        ScriptCharacter charB1 = charOf(CHAR_B1, SCRIPT_B, "管家", 2);
        when(scriptCharacterMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(charA1, charA2, charB1));
        when(scriptCharacterMapper.selectById(CHAR_A1)).thenReturn(charA1);
        when(scriptCharacterMapper.selectById(CHAR_A2)).thenReturn(charA2);
        when(scriptCharacterMapper.selectById(CHAR_B1)).thenReturn(charB1);

        when(dmSkillMapper.insert(any(DmSkill.class))).thenAnswer(inv -> {
            DmSkill s = inv.getArgument(0);
            storedSkills.add(s);
            return 1;
        });
        when(dmSkillMapper.selectList(any())).thenAnswer(inv -> new ArrayList<>(storedSkills));
        when(dmSkillMapper.selectById(any())).thenAnswer(inv -> {
            Object id = inv.getArgument(0);
            for (DmSkill s : storedSkills) {
                if (String.valueOf(s.getSkillId()).equals(String.valueOf(id))) {
                    return s;
                }
            }
            return null;
        });
        when(dmSkillMapper.selectCount(any())).thenReturn(0L);
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of());
        when(dmStaffMapper.update(any(), any())).thenReturn(1);
    }

    // D01：新增 901→101、102 与 902→201，一次提交 → 1 条人员 + 3 条类型 3 技能
    @Test
    void D01_createTwoScriptsThreeCharacters() {
        when(dmStaffMapper.insert(any(DmStaff.class))).thenReturn(1);
        DmStaffCreateRequest req = createRequest();
        req.setScriptSkills(List.of(group(SCRIPT_A, CHAR_A1, CHAR_A2), group(SCRIPT_B, CHAR_B1)));

        service.create(req);

        assertThat(storedSkills).hasSize(3);
        assertThat(storedSkills.stream().map(DmSkill::getSkillType)).allMatch(t -> t == 3);
        assertThat(storedSkills.stream().map(DmSkill::getCharacterId))
                .containsExactlyInAnyOrder(CHAR_A1, CHAR_A2, CHAR_B1);
    }

    // D02：选本未选角色 / 同本两行 / 跨本伪造角色 → 报错
    @Test
    void D02_invalidGroupsRejected() {
        when(dmStaffMapper.insert(any(DmStaff.class))).thenReturn(1);
        DmStaffCreateRequest emptyRoles = createRequest();
        emptyRoles.setScriptSkills(List.of(group(SCRIPT_A)));
        assertThatThrownBy(() -> service.create(emptyRoles))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.SKILL_ROLE_REQUIRED.getCode()));

        DmStaffCreateRequest dupScript = createRequest();
        dupScript.setScriptSkills(List.of(group(SCRIPT_A, CHAR_A1), group(SCRIPT_A, CHAR_A2)));
        assertThatThrownBy(() -> service.create(dupScript))
                .isInstanceOf(BusinessException.class);

        DmStaffCreateRequest crossScript = createRequest();
        crossScript.setScriptSkills(List.of(group(SCRIPT_A, CHAR_B1)));
        assertThatThrownBy(() -> service.create(crossScript))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.SKILL_ROLE_MISMATCH.getCode()));
    }

    // D04：移除 101、新增 103、保留已有 102 → 101 逻辑删除、102 保留、103 新增
    @Test
    void D04_updateDiffPreservesKeptSkill() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        storedSkills.add(skill(7002L, SCRIPT_A, CHAR_A2, 2));
        when(dmStaffMapper.update(any(), any())).thenReturn(1);

        DmStaffCreateRequest req = createRequest();
        req.setRowVersion(0);
        req.setScriptSkills(List.of(group(SCRIPT_A, CHAR_A2)));

        service.update(DM_ID, req);

        // 保留 102，删除 101
        ArgumentCaptor<Long> deleted = ArgumentCaptor.forClass(Long.class);
        verify(dmSkillMapper, times(1)).deleteById(deleted.capture());
        assertThat(deleted.getValue()).isEqualTo(7001L);
        assertThat(storedSkills.stream().filter(s -> s.getCharacterId().equals(CHAR_A2))).hasSize(1);
    }

    // D06：省略 scriptSkills 不动技能；显式 [] 清空可编辑技能
    @Test
    void D06_nullPreserves_emptyClears() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        when(dmStaffMapper.update(any(), any())).thenReturn(1);

        DmStaffCreateRequest omit = createRequest();
        omit.setRowVersion(0);
        omit.setScriptSkills(null);
        service.update(DM_ID, omit);
        verify(dmSkillMapper, times(0)).deleteById(any(Long.class));

        DmStaffCreateRequest clear = createRequest();
        clear.setRowVersion(0);
        clear.setScriptSkills(List.of());
        service.update(DM_ID, clear);
        verify(dmSkillMapper, times(1)).deleteById(7001L);
    }

    // D07：引用已停用剧本的旧技能视为只读，不纳入默认差量删除，也不出现在 scriptSkills 回显
    @Test
    void D07_disabledScriptSkillIsReadOnly() {
        when(scriptMapper.selectBatchIds(anyCollection()))
                .thenReturn(List.of(script(SCRIPT_A, "雾港", 2)));
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));

        DmStaffDetailResponse detail = service.getDetail(DM_ID);
        assertThat(detail.getScriptSkills()).isEmpty();
        assertThat(detail.getSkills()).hasSize(1); // 仍保留在原始 skills 列表

        when(dmStaffMapper.update(any(), any())).thenReturn(1);
        DmStaffCreateRequest req = createRequest();
        req.setRowVersion(0);
        req.setScriptSkills(List.of());
        service.update(DM_ID, req);
        verify(dmSkillMapper, times(0)).deleteById(any(Long.class)); // 不删除只读失效技能
    }

    // D09：有进行中/未来排班引用该角色技能且无整本兜底时删除 → SKILL_IN_USE
    @Test
    void D09_removeSkillInUseRejected() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of(assignmentRow(801L, CHAR_A1, 1, "船长")));
        when(dmStaffMapper.update(any(), any())).thenReturn(1);

        DmStaffCreateRequest req = createRequest();
        req.setRowVersion(0);
        req.setScriptSkills(List.of());
        assertThatThrownBy(() -> service.update(DM_ID, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.SKILL_IN_USE.getCode()));
    }

    // ========== 单条/批量写入校验 ==========

    @Test
    void addType2Skill_usesDbScriptNameAndRejectsCharacterId() {
        DmSkillRequest req = new DmSkillRequest();
        req.setSkillType(2);
        req.setRefId(SCRIPT_A);
        req.setProficiency(3);
        req.setRefName("伪造名");
        DmSkillResponse resp = service.addSkill(DM_ID, req);
        assertThat(resp.getRefName()).isEqualTo("雾港");
        assertThat(resp.getCharacterId()).isNull();
        assertThat(resp.getSkillType()).isEqualTo(2);
        verify(dmSkillMapper).insert(any(DmSkill.class));

        DmSkillRequest withChar = new DmSkillRequest();
        withChar.setSkillType(2);
        withChar.setRefId(SCRIPT_A);
        withChar.setCharacterId(CHAR_A1);
        withChar.setProficiency(3);
        assertThatThrownBy(() -> service.addSkill(DM_ID, withChar))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_SKILL_INVALID.getCode()));
    }

    @Test
    void addType2Skill_rejectsDisabledScriptAndCrossStoreCharacter() {
        when(scriptMapper.selectById(SCRIPT_A)).thenReturn(script(SCRIPT_A, "雾港", 2));
        DmSkillRequest disabled = new DmSkillRequest();
        disabled.setSkillType(2);
        disabled.setRefId(SCRIPT_A);
        disabled.setProficiency(3);
        assertThatThrownBy(() -> service.addSkill(DM_ID, disabled))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_SKILL_INVALID.getCode()));

        // 伪造角色归属：CHAR_B1 属于 SCRIPT_B
        DmSkillRequest wrongChar = new DmSkillRequest();
        wrongChar.setSkillType(3);
        wrongChar.setRefId(SCRIPT_A);
        wrongChar.setCharacterId(CHAR_B1);
        wrongChar.setProficiency(3);
        assertThatThrownBy(() -> service.addSkill(DM_ID, wrongChar))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_SKILL_INVALID.getCode()));

        // 跨店剧本
        Script otherStore = script(SCRIPT_A, "异店本", 1);
        otherStore.setStoreId(999L);
        when(scriptMapper.selectById(SCRIPT_A)).thenReturn(otherStore);
        DmSkillRequest crossStore = new DmSkillRequest();
        crossStore.setSkillType(2);
        crossStore.setRefId(SCRIPT_A);
        crossStore.setProficiency(3);
        assertThatThrownBy(() -> service.addSkill(DM_ID, crossStore))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_SKILL_INVALID.getCode()));
    }

    @Test
    void batchAdd_insertsAllOnceAndBumpsOnce() {
        when(dmSkillMapper.selectCount(any())).thenReturn(0L);
        DmSkillBatchRequest req = new DmSkillBatchRequest();
        req.setRowVersion(0);
        req.setItems(List.of(
                item(SCRIPT_A, CHAR_A1, 4),
                item(SCRIPT_A, CHAR_A2, 2),
                item(SCRIPT_B, CHAR_B1, 3)));
        List<DmSkillResponse> res = service.addSkillBatch(DM_ID, req);
        assertThat(res).hasSize(3);
        assertThat(storedSkills).hasSize(3);
        assertThat(storedSkills.stream().map(DmSkill::getCharacterId))
                .containsExactlyInAnyOrder(CHAR_A1, CHAR_A2, CHAR_B1);
        verify(dmSkillMapper, times(3)).insert(any(DmSkill.class));
        verify(dmStaffMapper, times(1)).update(any(), any());
    }

    @Test
    void batchAdd_invalidSecondItemRollsBackWholeBatch() {
        DmSkillBatchRequest req = new DmSkillBatchRequest();
        req.setRowVersion(0);
        req.setItems(List.of(
                item(SCRIPT_A, CHAR_A1, 4),
                item(SCRIPT_A, CHAR_B1, 2))); // CHAR_B1 不属于 SCRIPT_A
        assertThatThrownBy(() -> service.addSkillBatch(DM_ID, req))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.DM_SKILL_INVALID.getCode()));
        verify(dmSkillMapper, never()).insert(any(DmSkill.class));
        verify(dmStaffMapper, never()).update(any(), any());
    }

    @Test
    void batchAdd_rejectsEmptyDuplicateExistingAndStaleVersion() {
        DmSkillBatchRequest empty = new DmSkillBatchRequest();
        empty.setRowVersion(0);
        empty.setItems(List.of());
        assertThatThrownBy(() -> service.addSkillBatch(DM_ID, empty))
                .isInstanceOf(BusinessException.class);

        DmSkillBatchRequest duplicate = new DmSkillBatchRequest();
        duplicate.setRowVersion(0);
        duplicate.setItems(List.of(item(SCRIPT_A, CHAR_A1, 2), item(SCRIPT_A, CHAR_A1, 3)));
        assertThatThrownBy(() -> service.addSkillBatch(DM_ID, duplicate))
                .isInstanceOf(BusinessException.class);

        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        DmSkillBatchRequest existing = new DmSkillBatchRequest();
        existing.setRowVersion(0);
        existing.setItems(List.of(item(SCRIPT_A, CHAR_A1, 2)));
        assertThatThrownBy(() -> service.addSkillBatch(DM_ID, existing))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.CONFLICT.getCode()));

        DmSkillBatchRequest stale = new DmSkillBatchRequest();
        stale.setRowVersion(5);
        stale.setItems(List.of(item(SCRIPT_A, CHAR_A2, 2)));
        assertThatThrownBy(() -> service.addSkillBatch(DM_ID, stale))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.STALE_VERSION.getCode()));
        verify(dmSkillMapper, never()).insert(any(DmSkill.class));
    }

    // ========== 删除保护：按移除后是否仍有资格判断 ==========

    @Test
    void removeWholeBook_allowedWhenSpecificStillCoversFutureLead() {
        storedSkills.add(skill(7001L, SCRIPT_A, null, 2, 2)); // 整本
        storedSkills.add(skill(7002L, SCRIPT_A, CHAR_A1, 3));
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of(assignmentRow(801L, CHAR_A1, 1, "船长")));
        service.removeSkill(DM_ID, 7001L);
        verify(dmSkillMapper).deleteById(7001L);
    }

    @Test
    void removeWholeBook_blockedWhenFutureLeadLosesQualification() {
        storedSkills.add(skill(7001L, SCRIPT_A, null, 2, 2));
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of(assignmentRow(801L, CHAR_A1, 1, "船长")));
        assertThatThrownBy(() -> service.removeSkill(DM_ID, 7001L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> {
                    BusinessException be = (BusinessException) e;
                    assertThat(be.getCode()).isEqualTo(ErrorCode.SKILL_IN_USE.getCode());
                    assertThat(be.getMessage()).contains("801").contains("船长");
                });
        verify(dmSkillMapper, never()).deleteById(anyLong());
    }

    @Test
    void removeSpecific_allowedWhenWholeBookStillCoversLead() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        storedSkills.add(skill(7002L, SCRIPT_A, null, 2, 2));
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of(assignmentRow(801L, CHAR_A1, 1, "船长")));
        service.removeSkill(DM_ID, 7001L);
        verify(dmSkillMapper).deleteById(7001L);
    }

    @Test
    void removeSpecific_nonLeadReferenceKeepsLegacyProtection() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        storedSkills.add(skill(7002L, SCRIPT_A, null, 2, 2));
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of(assignmentRow(802L, CHAR_A1, 2, "船长")));
        assertThatThrownBy(() -> service.removeSkill(DM_ID, 7001L))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getCode())
                        .isEqualTo(ErrorCode.SKILL_IN_USE.getCode()));
    }

    @Test
    void applyScriptSkills_checksFinalSetOnce() {
        // 现有整本 + 船长单项；旧客户端整组替换清空具体角色 -> 整本仍在，未来主角可继续演
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        storedSkills.add(skill(7002L, SCRIPT_A, null, 2, 2));
        when(scheduleMapper.selectFutureAssignmentsByDmScript(any(), any(), any(), any()))
                .thenReturn(List.of(assignmentRow(801L, CHAR_A1, 1, "船长")));
        DmStaffCreateRequest req = createRequest();
        req.setRowVersion(0);
        req.setScriptSkills(List.of());
        service.update(DM_ID, req);
        verify(dmSkillMapper).deleteById(7001L);
    }

    @Test
    void basicInfoUpdateWithoutSkillsDoesNotTouchSkillRows() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        storedSkills.add(skill(7002L, SCRIPT_A, null, 2, 2));
        DmStaffCreateRequest req = createRequest();
        req.setRowVersion(0);
        req.setPhone("13900000000");
        service.update(DM_ID, req);
        verify(dmSkillMapper, never()).insert(any(DmSkill.class));
        verify(dmSkillMapper, never()).deleteById(anyLong());
    }

    @Test
    void removeSkillAndBatchAdd_lockStoreBeforeStaffReads() {
        storedSkills.add(skill(7001L, SCRIPT_A, CHAR_A1, 3));
        service.removeSkill(DM_ID, 7001L);
        InOrder removeOrder = inOrder(storeMapper, dmStaffMapper, dmSkillMapper);
        removeOrder.verify(storeMapper).lockStore(STORE_ID);
        removeOrder.verify(dmStaffMapper).lockById(STORE_ID, DM_ID);
        removeOrder.verify(dmSkillMapper).selectById(7001L);

        DmSkillBatchRequest req = new DmSkillBatchRequest();
        req.setRowVersion(0);
        req.setItems(List.of(item(SCRIPT_A, CHAR_A2, 2)));
        service.addSkillBatch(DM_ID, req);
        InOrder batchOrder = inOrder(storeMapper, dmStaffMapper);
        batchOrder.verify(storeMapper).lockStore(STORE_ID);
        batchOrder.verify(dmStaffMapper).lockById(STORE_ID, DM_ID);
    }

    private ScheduleAssignmentRow assignmentRow(Long scheduleId, Long characterId, int roleType, String name) {
        ScheduleAssignmentRow row = new ScheduleAssignmentRow();
        row.setScheduleId(scheduleId);
        row.setCharacterId(characterId);
        row.setRoleTypeSnapshot(roleType);
        row.setCharacterNameSnapshot(name);
        return row;
    }

    private DmSkillBatchItem item(Long refId, Long charId, int proficiency) {
        DmSkillBatchItem it = new DmSkillBatchItem();
        it.setRefId(refId);
        it.setCharacterId(charId);
        it.setProficiency(proficiency);
        return it;
    }

    // ========== 辅助 ==========

    private DmStaffCreateRequest createRequest() {
        DmStaffCreateRequest req = new DmStaffCreateRequest();
        req.setName("甲");
        req.setPhone("13800000000");
        req.setEmploymentType(1);
        return req;
    }

    private ScriptSkillGroupRequest group(Long scriptId, Long... charIds) {
        ScriptSkillGroupRequest g = new ScriptSkillGroupRequest();
        g.setScriptId(scriptId);
        g.setCharacterIds(List.of(charIds));
        return g;
    }

    private Script script(Long id, String name, int status) {
        Script s = new Script();
        s.setScriptId(id);
        s.setStoreId(STORE_ID);
        s.setName(name);
        s.setStatus(status);
        return s;
    }

    private ScriptCharacter charOf(Long id, Long scriptId, String name, int roleType) {
        ScriptCharacter c = new ScriptCharacter();
        c.setCharacterId(id);
        c.setScriptId(scriptId);
        c.setStoreId(STORE_ID);
        c.setName(name);
        c.setRoleType(roleType);
        return c;
    }

    private DmSkill skill(Long skillId, Long scriptId, Long charId, int proficiency) {
        return skill(skillId, scriptId, charId, 3, proficiency);
    }

    private DmSkill skill(Long skillId, Long scriptId, Long charId, int skillType, int proficiency) {
        DmSkill s = new DmSkill();
        s.setSkillId(skillId);
        s.setDmId(DM_ID);
        s.setSkillType(skillType);
        s.setRefId(scriptId);
        s.setCharacterId(charId);
        s.setProficiency(proficiency);
        return s;
    }
}
