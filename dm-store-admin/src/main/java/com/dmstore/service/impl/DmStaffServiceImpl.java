package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.ScheduleAssignmentRow;
import com.dmstore.dto.request.DmSkillBatchItem;
import com.dmstore.dto.request.DmSkillBatchRequest;
import com.dmstore.dto.request.DmSkillRequest;
import com.dmstore.dto.request.DmStaffCreateRequest;
import com.dmstore.dto.request.ScriptSkillGroupRequest;
import com.dmstore.dto.response.DmSkillResponse;
import com.dmstore.dto.response.DmStaffDetailResponse;
import com.dmstore.dto.response.DmStaffResponse;
import com.dmstore.dto.response.ScriptSkillCharacterResponse;
import com.dmstore.dto.response.ScriptSkillGroupResponse;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.enums.ScriptStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.service.DmStaffService;
import com.dmstore.service.support.DmSkillMatcher;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DmStaffServiceImpl implements DmStaffService {

    private final DmStaffMapper dmStaffMapper;
    private final DmSkillMapper dmSkillMapper;
    private final ScriptMapper scriptMapper;
    private final ScriptCharacterMapper scriptCharacterMapper;
    private final ScheduleMapper scheduleMapper;
    private final StoreMapper storeMapper;
    private final DmSkillMatcher dmSkillMatcher;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public DmStaff create(DmStaffCreateRequest request) {
        Long storeId = requireStoreId();
        storeMapper.lockStore(storeId);

        DmStaff staff = new DmStaff();
        staff.setDmId(snowflakeIdUtil.nextId());
        staff.setStoreId(storeId);
        staff.setName(request.getName().trim());
        staff.setPhone(request.getPhone());
        staff.setEmploymentType(request.getEmploymentType());
        staff.setDailyBasePay(toCents(request.getDailyBasePay()));
        staff.setHourlyBasePay(toCents(request.getHourlyBasePay()));
        staff.setDefaultLeadPay(toCents(request.getDefaultLeadPay()));
        staff.setDefaultSupportPay(toCents(request.getDefaultSupportPay()));
        staff.setDefaultCameoPay(toCents(request.getDefaultCameoPay()));
        staff.setSeniorityMonths(request.getSeniorityMonths());
        staff.setSeniorityBonus(toCents(request.getSeniorityBonus()));
        staff.setAvatarUrl(request.getAvatarUrl());
        staff.setIntro(request.getIntro());
        staff.setStatus(1);
        staff.setJoinedAt(request.getJoinedAt() != null ? request.getJoinedAt() : LocalDate.now());
        staff.setRowVersion(0);
        staff.setCreatedAt(LocalDateTime.now());
        staff.setUpdatedAt(LocalDateTime.now());
        dmStaffMapper.insert(staff);

        applyScriptSkills(storeId, staff.getDmId(), request.getScriptSkills(), LocalDateTime.now());
        return dmStaffMapper.selectById(staff.getDmId());
    }

    @Override
    @Transactional
    public DmStaff update(Long dmId, DmStaffCreateRequest request) {
        Long storeId = requireStoreId();
        storeMapper.lockStore(storeId);
        DmStaff staff = dmStaffMapper.lockById(storeId, dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        if (request.getRowVersion() == null || !request.getRowVersion().equals(staff.getRowVersion())) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "DM已被修改，请刷新后重试（当前版本：" + staff.getRowVersion() + "）");
        }

        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<DmStaff> uw = new LambdaUpdateWrapper<>();
        uw.eq(DmStaff::getDmId, dmId)
                .eq(DmStaff::getStoreId, storeId)
                .eq(DmStaff::getRowVersion, request.getRowVersion())
                .set(DmStaff::getName, request.getName().trim())
                .set(DmStaff::getPhone, request.getPhone())
                .set(DmStaff::getEmploymentType, request.getEmploymentType())
                .set(request.getDailyBasePay() != null, DmStaff::getDailyBasePay, toCents(request.getDailyBasePay()))
                .set(request.getHourlyBasePay() != null, DmStaff::getHourlyBasePay, toCents(request.getHourlyBasePay()))
                .set(request.getDefaultLeadPay() != null, DmStaff::getDefaultLeadPay, toCents(request.getDefaultLeadPay()))
                .set(request.getDefaultSupportPay() != null, DmStaff::getDefaultSupportPay, toCents(request.getDefaultSupportPay()))
                .set(request.getDefaultCameoPay() != null, DmStaff::getDefaultCameoPay, toCents(request.getDefaultCameoPay()))
                .set(request.getSeniorityMonths() != null, DmStaff::getSeniorityMonths, request.getSeniorityMonths())
                .set(request.getSeniorityBonus() != null, DmStaff::getSeniorityBonus, toCents(request.getSeniorityBonus()))
                .set(request.getAvatarUrl() != null, DmStaff::getAvatarUrl, request.getAvatarUrl())
                .set(request.getIntro() != null, DmStaff::getIntro, request.getIntro())
                .set(request.getJoinedAt() != null, DmStaff::getJoinedAt, request.getJoinedAt())
                .set(DmStaff::getUpdatedAt, now)
                .setSql("row_version = row_version + 1");
        int updated = dmStaffMapper.update(null, uw);
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "DM已被修改，请刷新后重试");
        }

        applyScriptSkills(storeId, dmId, request.getScriptSkills(), now);
        return dmStaffMapper.selectById(dmId);
    }

    @Override
    public DmStaff getById(Long dmId) {
        Long storeId = securityUtil.getCurrentStoreId();
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null || !Objects.equals(staff.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        return staff;
    }

    @Override
    public Page<DmStaffResponse> list(Integer page, Integer size, Integer status, Integer employmentType) {
        Long storeId = securityUtil.getCurrentStoreId();
        LambdaQueryWrapper<DmStaff> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DmStaff::getStoreId, storeId);
        if (status != null) {
            wrapper.eq(DmStaff::getStatus, status);
        }
        if (employmentType != null) {
            wrapper.eq(DmStaff::getEmploymentType, employmentType);
        }
        wrapper.orderByDesc(DmStaff::getCreatedAt);

        Page<DmStaff> pg = new Page<>(page, size);
        Page<DmStaff> result = dmStaffMapper.selectPage(pg, wrapper);

        List<DmStaffResponse> records = result.getRecords().stream()
                .map(DmStaffResponse::from)
                .collect(Collectors.toList());

        Page<DmStaffResponse> responsePage = new Page<>(page, size, result.getTotal());
        responsePage.setRecords(records);
        return responsePage;
    }

    @Override
    @Transactional
    public void delete(Long dmId) {
        Long storeId = requireStoreId();
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null || !Objects.equals(staff.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        staff.setStatus(3);
        staff.setLeftAt(LocalDate.now());
        staff.setUpdatedAt(LocalDateTime.now());
        dmStaffMapper.updateById(staff);
    }

    @Override
    @Transactional
    public DmSkillResponse addSkill(Long dmId, DmSkillRequest request) {
        Long storeId = requireStoreId();
        storeMapper.lockStore(storeId);
        DmStaff staff = dmStaffMapper.lockById(storeId, dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }

        int skillType = request.getSkillType();
        String refName;
        if (skillType == 1) {
            if (request.getRefName() == null || request.getRefName().isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本类型技能必须指定类型名称");
            }
            refName = request.getRefName();
        } else if (skillType == 2) {
            if (request.getRefId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本技能必须指定剧本ID");
            }
            if (request.getCharacterId() != null) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "具体剧本技能不接受角色ID");
            }
            Script script = requireActiveScript(storeId, request.getRefId());
            refName = script.getName();
        } else if (skillType == 3) {
            if (request.getRefId() == null || request.getCharacterId() == null) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "角色技能必须指定剧本ID与角色ID");
            }
            requireActiveScript(storeId, request.getRefId());
            ScriptCharacter character = scriptCharacterMapper.selectById(request.getCharacterId());
            if (character == null
                    || !Objects.equals(character.getScriptId(), request.getRefId())
                    || !Objects.equals(character.getStoreId(), storeId)) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "角色不属于指定剧本或已删除");
            }
            refName = character.getName();
        } else {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "技能类型值无效");
        }

        LambdaQueryWrapper<DmSkill> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(DmSkill::getDmId, dmId).eq(DmSkill::getSkillType, skillType);
        if (skillType == 3) {
            existWrapper.eq(DmSkill::getCharacterId, request.getCharacterId());
        } else if (request.getRefId() != null) {
            existWrapper.eq(DmSkill::getRefId, request.getRefId());
        } else if (request.getRefName() != null) {
            existWrapper.eq(DmSkill::getRefName, request.getRefName());
        }
        if (dmSkillMapper.selectCount(existWrapper) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该技能已存在");
        }

        LocalDateTime now = LocalDateTime.now();
        DmSkill skill = new DmSkill();
        skill.setSkillId(snowflakeIdUtil.nextId());
        skill.setDmId(dmId);
        skill.setSkillType(skillType);
        skill.setRefId(request.getRefId());
        skill.setRefName(refName != null ? refName : "");
        skill.setProficiency(request.getProficiency() != null ? request.getProficiency() : 2);
        skill.setCharacterId(skillType == 3 ? request.getCharacterId() : null);
        skill.setCreatedAt(now);
        skill.setUpdatedAt(now);
        dmSkillMapper.insert(skill);
        bumpStaffVersion(storeId, dmId, staff.getRowVersion());
        return DmSkillResponse.from(skill);
    }

    @Override
    @Transactional
    public List<DmSkillResponse> addSkillBatch(Long dmId, DmSkillBatchRequest request) {
        Long storeId = requireStoreId();
        storeMapper.lockStore(storeId);
        DmStaff staff = dmStaffMapper.lockById(storeId, dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        if (request == null || request.getRowVersion() == null
                || !request.getRowVersion().equals(staff.getRowVersion())) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "DM已被修改，请刷新后重试（当前版本：" + staff.getRowVersion() + "）");
        }
        List<DmSkillBatchItem> items = request.getItems();
        if (items == null || items.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "技能批次不能为空");
        }
        Set<Long> seenChars = new HashSet<>();
        Set<Long> scriptIds = new HashSet<>();
        Set<Long> charIds = new HashSet<>();
        for (int i = 0; i < items.size(); i++) {
            DmSkillBatchItem item = items.get(i);
            if (item == null || item.getRefId() == null || item.getCharacterId() == null
                    || item.getProficiency() == null
                    || item.getProficiency() < 1 || item.getProficiency() > 4) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                        "第" + (i + 1) + "项技能无效（需包含剧本、角色与1-4星熟练度）");
            }
            if (!seenChars.add(item.getCharacterId())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                        "角色技能重复：" + item.getCharacterId());
            }
            scriptIds.add(item.getRefId());
            charIds.add(item.getCharacterId());
        }
        Map<Long, Script> scripts = loadScripts(storeId, scriptIds);
        for (Long scriptId : scriptIds) {
            Script script = scripts.get(scriptId);
            if (script == null || !Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(),
                        "剧本不存在、已停用或不属于本店：" + scriptId);
            }
        }
        Map<Long, ScriptCharacter> characters = loadCharacters(storeId, charIds);
        for (DmSkillBatchItem item : items) {
            ScriptCharacter ch = characters.get(item.getCharacterId());
            if (ch == null || !Objects.equals(ch.getScriptId(), item.getRefId())) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(),
                        "角色不属于指定剧本或已删除：" + item.getCharacterId());
            }
        }
        List<DmSkill> existing = dmSkillMapper.selectList(new LambdaQueryWrapper<DmSkill>()
                .eq(DmSkill::getDmId, dmId)
                .eq(DmSkill::getSkillType, 3)
                .in(DmSkill::getCharacterId, charIds));
        Set<Long> existingChars = existing == null ? Collections.emptySet()
                : existing.stream().map(DmSkill::getCharacterId).filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        for (DmSkillBatchItem item : items) {
            if (existingChars.contains(item.getCharacterId())) {
                throw new BusinessException(ErrorCode.CONFLICT.getCode(),
                        "该角色技能已存在：" + characters.get(item.getCharacterId()).getName());
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<DmSkillResponse> result = new ArrayList<>();
        for (DmSkillBatchItem item : items) {
            ScriptCharacter ch = characters.get(item.getCharacterId());
            DmSkill skill = new DmSkill();
            skill.setSkillId(snowflakeIdUtil.nextId());
            skill.setDmId(dmId);
            skill.setSkillType(3);
            skill.setRefId(item.getRefId());
            skill.setRefName(ch.getName());
            skill.setProficiency(item.getProficiency());
            skill.setCharacterId(item.getCharacterId());
            skill.setCreatedAt(now);
            skill.setUpdatedAt(now);
            dmSkillMapper.insert(skill);
            result.add(DmSkillResponse.from(skill));
        }
        bumpStaffVersion(storeId, dmId, staff.getRowVersion());
        return result;
    }

    @Override
    @Transactional
    public void removeSkill(Long dmId, Long skillId) {
        Long storeId = requireStoreId();
        storeMapper.lockStore(storeId);
        DmStaff staff = dmStaffMapper.lockById(storeId, dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        DmSkill skill = dmSkillMapper.selectById(skillId);
        if (skill == null || !Objects.equals(skill.getDmId(), dmId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "技能不存在");
        }
        List<DmSkill> current = dmSkillMapper.selectList(new LambdaQueryWrapper<DmSkill>()
                .eq(DmSkill::getDmId, dmId));
        if (current == null) {
            current = Collections.emptyList();
        }
        List<DmSkill> remaining = current.stream()
                .filter(s -> !Objects.equals(s.getSkillId(), skillId))
                .collect(Collectors.toList());
        assertRemovalAllowed(storeId, dmId, List.of(skill), remaining, LocalDateTime.now());
        dmSkillMapper.deleteById(skillId);
        bumpStaffVersion(storeId, dmId, staff.getRowVersion());
    }

    /** 校验剧本属于本店、未删除且启用 */
    private Script requireActiveScript(Long storeId, Long scriptId) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null || !Objects.equals(script.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "剧本不存在或不属于本店");
        }
        if (!Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())) {
            throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "剧本已停用，不可配置技能");
        }
        return script;
    }

    /**
     * 按移除后的最终技能集合核验进行中/未来排班：
     * - 整本技能（类型 2）影响本剧本所有主角；移除后若仍有该角色具体技能则放行
     * - 具体角色技能（类型 3）仅影响对应角色；有效整本可补足资格
     * - 保留原有非主角具体技能引用保护，不扩展为配角需要技能
     */
    private void assertRemovalAllowed(Long storeId, Long dmId, List<DmSkill> removedSkills,
                                      List<DmSkill> remainingSkills, LocalDateTime asOf) {
        if (removedSkills == null || removedSkills.isEmpty()) {
            return;
        }
        List<String> blocked = new ArrayList<>();
        for (DmSkill removed : removedSkills) {
            if (removed == null || removed.getRefId() == null) {
                continue;
            }
            if (!Objects.equals(removed.getSkillType(), 2) && !Objects.equals(removed.getSkillType(), 3)) {
                continue;
            }
            List<ScheduleAssignmentRow> rows = scheduleMapper.selectFutureAssignmentsByDmScript(
                    storeId, removed.getRefId(), dmId, asOf);
            if (rows == null || rows.isEmpty()) {
                continue;
            }
            boolean whole = Objects.equals(removed.getSkillType(), 2);
            for (ScheduleAssignmentRow row : rows) {
                if (row == null || row.getCharacterId() == null) {
                    continue;
                }
                boolean lead = Objects.equals(row.getRoleTypeSnapshot(), 1);
                if (whole) {
                    if (!lead) {
                        // 整本技能不约束配角/客串排班
                        continue;
                    }
                    if (!dmSkillMatcher.qualifies(remainingSkills, removed.getRefId(), dmId, row.getCharacterId())) {
                        blocked.add(describeBlocked(row));
                    }
                } else {
                    if (!Objects.equals(removed.getCharacterId(), row.getCharacterId())) {
                        continue;
                    }
                    if (lead) {
                        if (!dmSkillMatcher.qualifies(remainingSkills, removed.getRefId(), dmId, row.getCharacterId())) {
                            blocked.add(describeBlocked(row));
                        }
                    } else {
                        // 原有非主角具体技能引用保护
                        blocked.add(describeBlocked(row));
                    }
                }
            }
        }
        if (!blocked.isEmpty()) {
            String detail = blocked.stream().distinct().collect(Collectors.joining("、"));
            throw new BusinessException(ErrorCode.SKILL_IN_USE.getCode(),
                    "移除后仍被进行中或未来排班引用/缺少技能资格（" + detail + "），请先调班");
        }
    }

    private String describeBlocked(ScheduleAssignmentRow row) {
        String charName = row.getCharacterNameSnapshot() != null
                ? row.getCharacterNameSnapshot() : ("角色" + row.getCharacterId());
        return "排班ID:" + row.getScheduleId() + "（角色:" + charName + "）";
    }

    @Override
    public List<DmSkillResponse> getSkills(Long dmId) {
        Long storeId = securityUtil.getCurrentStoreId();
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null || !Objects.equals(staff.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        LambdaQueryWrapper<DmSkill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DmSkill::getDmId, dmId)
                .orderByAsc(DmSkill::getSkillType)
                .orderByDesc(DmSkill::getProficiency);
        List<DmSkillResponse> skills = dmSkillMapper.selectList(wrapper).stream()
                .map(DmSkillResponse::from)
                .collect(Collectors.toList());
        Set<Long> scriptIds = skills.stream().map(DmSkillResponse::getRefId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> scriptNames = new HashMap<>();
        if (!scriptIds.isEmpty()) {
            for (Script script : scriptMapper.selectBatchIds(scriptIds)) {
                scriptNames.put(script.getScriptId(), script.getName());
            }
        }
        for (DmSkillResponse skill : skills) {
            if (skill.getRefId() != null) {
                skill.setScriptName(scriptNames.get(skill.getRefId()));
            }
        }
        return skills;
    }

    @Override
    public DmStaffDetailResponse getDetail(Long dmId) {
        DmStaff staff = getById(dmId);
        DmStaffDetailResponse detail = new DmStaffDetailResponse();
        copyBaseFields(DmStaffResponse.from(staff), detail);
        detail.setSkills(getSkills(dmId));
        detail.setScriptSkills(buildScriptSkills(staff.getStoreId(), dmId));
        return detail;
    }

    // ========== 内部方法 ==========

    private Long requireStoreId() {
        Long storeId = securityUtil.getCurrentStoreId();
        if (storeId == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN.getCode(), "缺少门店上下文");
        }
        return storeId;
    }

    private void copyBaseFields(DmStaffResponse base, DmStaffDetailResponse detail) {
        detail.setDmId(base.getDmId());
        detail.setStoreId(base.getStoreId());
        detail.setName(base.getName());
        detail.setPhone(base.getPhone());
        detail.setEmploymentType(base.getEmploymentType());
        detail.setDailyBasePay(base.getDailyBasePay());
        detail.setHourlyBasePay(base.getHourlyBasePay());
        detail.setDefaultLeadPay(base.getDefaultLeadPay());
        detail.setDefaultSupportPay(base.getDefaultSupportPay());
        detail.setDefaultCameoPay(base.getDefaultCameoPay());
        detail.setSeniorityMonths(base.getSeniorityMonths());
        detail.setSeniorityBonus(base.getSeniorityBonus());
        detail.setAvatarUrl(base.getAvatarUrl());
        detail.setIntro(base.getIntro());
        detail.setStatus(base.getStatus());
        detail.setJoinedAt(base.getJoinedAt());
        detail.setLeftAt(base.getLeftAt());
        detail.setRowVersion(base.getRowVersion());
        detail.setCreatedAt(base.getCreatedAt());
        detail.setUpdatedAt(base.getUpdatedAt());
    }

    /**
     * 差量写角色技能（skill_type=3）。缺省(null)=不动；[]=清空可编辑技能；非空=整组替换。
     * 引用已停用剧本/已删除角色的旧技能视为只读，不纳入默认差量删除。
     */
    private void applyScriptSkills(Long storeId, Long dmId, List<ScriptSkillGroupRequest> groups,
                                   LocalDateTime now) {
        if (groups == null) {
            return;
        }
        Map<String, SkillTarget> targets = validateScriptSkillGroups(storeId, groups);
        List<DmSkill> allCurrent = dmSkillMapper.selectList(new LambdaQueryWrapper<DmSkill>()
                .eq(DmSkill::getDmId, dmId));
        if (allCurrent == null) {
            allCurrent = Collections.emptyList();
        }
        List<DmSkill> current = allCurrent.stream()
                .filter(s -> Objects.equals(s.getSkillType(), 3))
                .collect(Collectors.toList());

        Set<Long> scriptIds = current.stream().map(DmSkill::getRefId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> charIds = current.stream().map(DmSkill::getCharacterId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Script> scripts = loadScripts(storeId, scriptIds);
        Map<Long, ScriptCharacter> characters = loadCharacters(storeId, charIds);

        Map<String, DmSkill> editableCurrent = new HashMap<>();
        for (DmSkill s : current) {
            Script script = scripts.get(s.getRefId());
            ScriptCharacter ch = characters.get(s.getCharacterId());
            boolean editable = script != null
                    && Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())
                    && ch != null && Objects.equals(ch.getScriptId(), s.getRefId());
            if (editable && s.getRefId() != null && s.getCharacterId() != null) {
                editableCurrent.put(s.getRefId() + ":" + s.getCharacterId(), s);
            }
        }

        List<DmSkill> removed = editableCurrent.entrySet().stream()
                .filter(e -> !targets.containsKey(e.getKey()))
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
        List<SkillTarget> toInsertTargets = targets.values().stream()
                .filter(t -> !editableCurrent.containsKey(t.key()))
                .collect(Collectors.toList());

        if (!removed.isEmpty()) {
            // 按最终保留集合一次核验（已保留的整本/具体角色可互相兜底）
            Set<Long> removedIds = removed.stream().map(DmSkill::getSkillId).collect(Collectors.toSet());
            List<DmSkill> finalSkills = allCurrent.stream()
                    .filter(s -> !removedIds.contains(s.getSkillId()))
                    .collect(Collectors.toList());
            for (SkillTarget t : toInsertTargets) {
                DmSkill planned = new DmSkill();
                planned.setDmId(dmId);
                planned.setSkillType(3);
                planned.setRefId(t.scriptId());
                planned.setRefName(t.characterName());
                planned.setCharacterId(t.characterId());
                planned.setProficiency(2);
                finalSkills.add(planned);
            }
            assertRemovalAllowed(storeId, dmId, removed, finalSkills, now);
            for (DmSkill s : removed) {
                dmSkillMapper.deleteById(s.getSkillId());
            }
        }

        // 插入：目标但当前缺失（含新建）
        for (SkillTarget t : toInsertTargets) {
            DmSkill skill = new DmSkill();
            skill.setSkillId(snowflakeIdUtil.nextId());
            skill.setDmId(dmId);
            skill.setSkillType(3);
            skill.setRefId(t.scriptId());
            skill.setRefName(t.characterName());
            skill.setProficiency(2);
            skill.setCharacterId(t.characterId());
            skill.setCreatedAt(now);
            skill.setUpdatedAt(now);
            dmSkillMapper.insert(skill);
        }
    }

    private Map<String, SkillTarget> validateScriptSkillGroups(Long storeId, List<ScriptSkillGroupRequest> groups) {
        if (groups.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, SkillTarget> result = new LinkedHashMap<>();
        Set<Long> seenScriptIds = new HashSet<>();
        Set<Long> allCharIds = new HashSet<>();
        for (int i = 0; i < groups.size(); i++) {
            ScriptSkillGroupRequest g = groups.get(i);
            if (g.getScriptId() == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "第" + (i + 1) + "组缺少剧本");
            }
            if (g.getCharacterIds() == null || g.getCharacterIds().isEmpty()) {
                throw new BusinessException(ErrorCode.SKILL_ROLE_REQUIRED.getCode(),
                        "所选剧本必须至少选择一个角色（第" + (i + 1) + "组）");
            }
            if (!seenScriptIds.add(g.getScriptId())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本重复：" + g.getScriptId());
            }
            for (Long cid : g.getCharacterIds()) {
                if (cid == null || !allCharIds.add(cid)) {
                    throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "角色重复或为空");
                }
            }
        }
        // 批量校验剧本与角色归属
        Map<Long, Script> scripts = loadScripts(storeId, seenScriptIds);
        for (ScriptSkillGroupRequest g : groups) {
            Script script = scripts.get(g.getScriptId());
            if (script == null || !Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())) {
                throw new BusinessException(ErrorCode.SKILL_ROLE_MISMATCH.getCode(),
                        "剧本不存在、已停用或不属于本店：" + g.getScriptId());
            }
        }
        Map<Long, ScriptCharacter> characters = loadCharacters(storeId, allCharIds);
        for (ScriptSkillGroupRequest g : groups) {
            for (Long cid : g.getCharacterIds()) {
                ScriptCharacter ch = characters.get(cid);
                if (ch == null || !Objects.equals(ch.getScriptId(), g.getScriptId())) {
                    throw new BusinessException(ErrorCode.SKILL_ROLE_MISMATCH.getCode(),
                            "角色不属于所选剧本或已删除：" + cid);
                }
                result.put(g.getScriptId() + ":" + cid,
                        new SkillTarget(g.getScriptId(), cid, ch.getName()));
            }
        }
        return result;
    }

    private Map<Long, Script> loadScripts(Long storeId, Set<Long> scriptIds) {
        if (scriptIds == null || scriptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, Script> map = new HashMap<>();
        for (Script s : scriptMapper.selectBatchIds(scriptIds)) {
            if (Objects.equals(s.getStoreId(), storeId)) {
                map.put(s.getScriptId(), s);
            }
        }
        return map;
    }

    private Map<Long, ScriptCharacter> loadCharacters(Long storeId, Set<Long> charIds) {
        if (charIds == null || charIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, ScriptCharacter> map = new HashMap<>();
        for (ScriptCharacter c : scriptCharacterMapper.selectBatchIds(charIds)) {
            if (Objects.equals(c.getStoreId(), storeId)) {
                map.put(c.getCharacterId(), c);
            }
        }
        return map;
    }

    private List<ScriptSkillGroupResponse> buildScriptSkills(Long storeId, Long dmId) {
        List<DmSkill> current = dmSkillMapper.selectList(new LambdaQueryWrapper<DmSkill>()
                .eq(DmSkill::getDmId, dmId).eq(DmSkill::getSkillType, 3)
                .orderByAsc(DmSkill::getRefId).orderByAsc(DmSkill::getCharacterId));
        if (current.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> scriptIds = current.stream().map(DmSkill::getRefId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> charIds = current.stream().map(DmSkill::getCharacterId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Script> scripts = loadScripts(storeId, scriptIds);
        Map<Long, ScriptCharacter> characters = loadCharacters(storeId, charIds);

        Map<Long, List<DmSkill>> byScript = new LinkedHashMap<>();
        for (DmSkill s : current) {
            Script script = scripts.get(s.getRefId());
            ScriptCharacter ch = characters.get(s.getCharacterId());
            boolean editable = script != null
                    && Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())
                    && ch != null && Objects.equals(ch.getScriptId(), s.getRefId());
            if (editable && s.getRefId() != null) {
                byScript.computeIfAbsent(s.getRefId(), k -> new ArrayList<>()).add(s);
            }
        }
        List<ScriptSkillGroupResponse> result = new ArrayList<>();
        for (Map.Entry<Long, List<DmSkill>> e : byScript.entrySet()) {
            ScriptSkillGroupResponse g = new ScriptSkillGroupResponse();
            g.setScriptId(e.getKey());
            g.setScriptName(scripts.get(e.getKey()).getName());
            g.setCharacterIds(e.getValue().stream().map(DmSkill::getCharacterId).collect(Collectors.toList()));
            g.setCharacters(e.getValue().stream().map(s -> {
                ScriptCharacter ch = characters.get(s.getCharacterId());
                ScriptSkillCharacterResponse cr = new ScriptSkillCharacterResponse();
                cr.setCharacterId(s.getCharacterId());
                cr.setName(ch != null ? ch.getName() : s.getRefName());
                cr.setRoleType(ch != null ? ch.getRoleType() : null);
                cr.setProficiency(s.getProficiency());
                return cr;
            }).collect(Collectors.toList()));
            result.add(g);
        }
        return result;
    }

    private void bumpStaffVersion(Long storeId, Long dmId, int expectedVersion) {
        int updated = dmStaffMapper.update(null, new LambdaUpdateWrapper<DmStaff>()
                .eq(DmStaff::getDmId, dmId)
                .eq(DmStaff::getStoreId, storeId)
                .eq(DmStaff::getRowVersion, expectedVersion)
                .set(DmStaff::getUpdatedAt, LocalDateTime.now())
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "DM已被修改，请刷新后重试");
        }
    }

    private static int toCents(BigDecimal yuan) {
        return yuan != null ? MoneyUtil.yuanToCents(yuan) : 0;
    }

    private record SkillTarget(Long scriptId, Long characterId, String characterName) {
        String key() {
            return scriptId + ":" + characterId;
        }
    }
}
