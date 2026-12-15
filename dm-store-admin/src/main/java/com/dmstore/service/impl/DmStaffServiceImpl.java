package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.DmSkillRequest;
import com.dmstore.dto.request.DmStaffCreateRequest;
import com.dmstore.dto.response.DmSkillResponse;
import com.dmstore.dto.response.DmStaffDetailResponse;
import com.dmstore.dto.response.DmStaffResponse;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.entity.SysUser;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.ScriptCharacterMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.DmStaffService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;

import java.time.LocalDate;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DmStaffServiceImpl implements DmStaffService {

    private final DmStaffMapper dmStaffMapper;
    private final DmSkillMapper dmSkillMapper;
    private final ScriptMapper scriptMapper;
    private final ScriptCharacterMapper scriptCharacterMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public DmStaff create(DmStaffCreateRequest request) {
        DmStaff staff = new DmStaff();
        staff.setDmId(snowflakeIdUtil.nextId());
        staff.setStoreId(securityUtil.getCurrentStoreId());
        staff.setName(request.getName());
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
        staff.setStatus(1); // 在职
        staff.setJoinedAt(request.getJoinedAt() != null ? request.getJoinedAt() : LocalDate.now());
        staff.setCreatedAt(LocalDateTime.now());
        staff.setUpdatedAt(LocalDateTime.now());
        dmStaffMapper.insert(staff);
        return staff;
    }

    @Override
    @Transactional
    public DmStaff update(Long dmId, DmStaffCreateRequest request) {
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        staff.setName(request.getName());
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
        if (request.getJoinedAt() != null) {
            staff.setJoinedAt(request.getJoinedAt());
        }
        staff.setUpdatedAt(LocalDateTime.now());
        dmStaffMapper.updateById(staff);
        return staff;
    }

    @Override
    public DmStaff getById(Long dmId) {
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        return staff;
    }

    @Override
    public Page<DmStaffResponse> list(Integer page, Integer size, Integer status, Integer employmentType) {
        LambdaQueryWrapper<DmStaff> wrapper = new LambdaQueryWrapper<>();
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
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }
        staff.setStatus(3); // 已离职
        staff.setLeftAt(java.time.LocalDate.now());
        staff.setUpdatedAt(LocalDateTime.now());
        dmStaffMapper.updateById(staff);
    }

    @Override
    @Transactional
    public DmSkillResponse addSkill(Long dmId, DmSkillRequest request) {
        // 校验DM存在
        DmStaff staff = dmStaffMapper.selectById(dmId);
        if (staff == null) {
            throw new BusinessException(ErrorCode.DM_NOT_FOUND);
        }

        // 条件校验
        if (request.getSkillType() == 1 && (request.getRefName() == null || request.getRefName().isBlank())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本类型技能必须指定类型名称");
        }
        if (request.getSkillType() == 2 && request.getRefId() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本技能必须指定剧本ID");
        }
        String refName = request.getRefName();
        if (request.getSkillType() == 3) {
            if (request.getRefId() == null) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "角色技能必须指定剧本ID");
            }
            if (request.getCharacterId() == null) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "角色技能必须指定角色ID");
            }
            Script script = scriptMapper.selectById(request.getRefId());
            if (script == null || !java.util.Objects.equals(script.getStoreId(), staff.getStoreId())) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(), "角色所属剧本不存在");
            }
            ScriptCharacter character = scriptCharacterMapper.selectById(request.getCharacterId());
            if (character == null
                    || !java.util.Objects.equals(character.getScriptId(), request.getRefId())
                    || !java.util.Objects.equals(character.getStoreId(), staff.getStoreId())) {
                throw new BusinessException(ErrorCode.DM_SKILL_INVALID.getCode(),
                        "角色不属于指定剧本或已删除");
            }
            refName = character.getName();
        }

        // 按有效目标键判重：类型 3 按 character_id，其余按 ref_id（空 ID 按名称）
        LambdaQueryWrapper<DmSkill> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(DmSkill::getDmId, dmId)
                .eq(DmSkill::getSkillType, request.getSkillType());
        if (request.getSkillType() == 3) {
            existWrapper.eq(DmSkill::getCharacterId, request.getCharacterId());
        } else if (request.getRefId() != null) {
            existWrapper.eq(DmSkill::getRefId, request.getRefId());
        } else if (request.getRefName() != null) {
            existWrapper.eq(DmSkill::getRefName, request.getRefName());
        }
        if (dmSkillMapper.selectCount(existWrapper) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "该技能已存在");
        }

        DmSkill skill = new DmSkill();
        skill.setSkillId(snowflakeIdUtil.nextId());
        skill.setDmId(dmId);
        skill.setSkillType(request.getSkillType());
        skill.setRefId(request.getRefId());
        skill.setRefName(refName != null ? refName : "");
        skill.setProficiency(request.getProficiency());
        skill.setCharacterId(request.getSkillType() == 3 ? request.getCharacterId() : null);
        skill.setCreatedAt(LocalDateTime.now());
        skill.setUpdatedAt(LocalDateTime.now());
        dmSkillMapper.insert(skill);
        return DmSkillResponse.from(skill);
    }

    @Override
    @Transactional
    public void removeSkill(Long dmId, Long skillId) {
        DmSkill skill = dmSkillMapper.selectById(skillId);
        if (skill == null || !skill.getDmId().equals(dmId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND.getCode(), "技能不存在");
        }
        dmSkillMapper.deleteById(skillId);
    }

    @Override
    public List<DmSkillResponse> getSkills(Long dmId) {
        LambdaQueryWrapper<DmSkill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DmSkill::getDmId, dmId)
                .orderByAsc(DmSkill::getSkillType)
                .orderByDesc(DmSkill::getProficiency);
        List<DmSkillResponse> skills = dmSkillMapper.selectList(wrapper).stream()
                .map(DmSkillResponse::from)
                .collect(Collectors.toList());
        // 解析剧本名称
        for (DmSkillResponse skill : skills) {
            if (skill.getRefId() != null) {
                Script script = scriptMapper.selectById(skill.getRefId());
                if (script != null) {
                    skill.setScriptName(script.getName());
                }
            }
        }
        return skills;
    }

    @Override
    public DmStaffDetailResponse getDetail(Long dmId) {
        DmStaff staff = getById(dmId);
        DmStaffResponse base = DmStaffResponse.from(staff);
        DmStaffDetailResponse detail = new DmStaffDetailResponse();
        // copy fields from base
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
        detail.setCreatedAt(base.getCreatedAt());
        detail.setUpdatedAt(base.getUpdatedAt());
        detail.setSkills(getSkills(dmId));
        return detail;
    }


    private static int toCents(java.math.BigDecimal yuan) {
        return yuan != null ? MoneyUtil.yuanToCents(yuan) : 0;
    }
}
