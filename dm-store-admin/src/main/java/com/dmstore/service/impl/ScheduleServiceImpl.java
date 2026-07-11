package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.CharacterAssignmentItem;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.AvailableDmResponse;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.ScheduleResponse;
import com.dmstore.entity.*;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.enums.ScheduleStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.*;
import com.dmstore.service.ScheduleService;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScheduleServiceImpl implements ScheduleService {

    private final ScheduleMapper scheduleMapper;
    private final DmStaffMapper dmStaffMapper;
    private final ScriptMapper scriptMapper;
    private final ScriptCharacterMapper scriptCharacterMapper;
    private final ScheduleCharacterAssignmentMapper scheduleCharacterAssignmentMapper;
    private final LeaveRecordMapper leaveRecordMapper;
    private final DmSkillMapper dmSkillMapper;
    private final NightShiftConfigMapper nightShiftConfigMapper;
    private final NightShiftOverrideMapper nightShiftOverrideMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public ScheduleResponse create(ScheduleCreateRequest request) {
        Long storeId = getCurrentStoreId();

        // 如果提供了角色分配，推导遗留的DM字段
        if (request.getCharacterAssignments() != null && !request.getCharacterAssignments().isEmpty()) {
            validateLeadCharactersAssigned(request.getScriptId(), request.getCharacterAssignments());
            deriveDmFieldsFromAssignments(request);
        }

        // 校验所有DM是否存在且可用
        validateDmsAvailable(request, null, request.getScheduleDate());

        Schedule schedule = new Schedule();
        schedule.setScheduleId(snowflakeIdUtil.nextId());
        schedule.setStoreId(storeId);
        schedule.setScriptId(request.getScriptId());
        schedule.setScheduleDate(request.getScheduleDate());
        schedule.setStartTime(request.getStartTime());
        schedule.setEndTime(request.getEndTime());
        schedule.setPlayerCount(request.getPlayerCount());
        schedule.setLeadDmId(request.getLeadDmId());
        schedule.setSupportDmIds(ScheduleResponse.toIdString(request.getSupportDmIds()));
        schedule.setCameoDmIds(ScheduleResponse.toIdString(request.getCameoDmIds()));
        schedule.setRoomName(request.getRoomName());
        schedule.setIsNightShift(request.getIsNightShift() != null ? request.getIsNightShift() : 0);
        // 排班无需状态流转，直接为「已排班」(借用 PUBLISHED 语义)
        schedule.setStatus(ScheduleStatusEnum.PUBLISHED.getCode());
        schedule.setRemark(request.getRemark());
        schedule.setCreatedBy(securityUtil.getCurrentUserId());
        schedule.setCreatedAt(LocalDateTime.now());
        schedule.setUpdatedAt(LocalDateTime.now());

        // 计算修仙补贴
        if (schedule.getIsNightShift() == 1) {
            schedule.setNightExtra(calculateNightExtra(storeId, request.getScheduleDate(),
                    request.getStartTime(), request.getEndTime()));
        }

        scheduleMapper.insert(schedule);

        // 保存角色分配
        if (request.getCharacterAssignments() != null && !request.getCharacterAssignments().isEmpty()) {
            syncCharacterAssignments(schedule.getScheduleId(), request.getCharacterAssignments());
        }

        return toResponse(schedule);
    }

    @Override
    @Transactional
    public ScheduleResponse update(Long scheduleId, ScheduleCreateRequest request) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        // 排班无状态流转，任何未删除排班均可修改

        // 如果提供了角色分配，推导遗留的DM字段
        if (request.getCharacterAssignments() != null && !request.getCharacterAssignments().isEmpty()) {
            validateLeadCharactersAssigned(request.getScriptId(), request.getCharacterAssignments());
            deriveDmFieldsFromAssignments(request);
        }

        // 校验DM可用性
        validateDmsAvailable(request, scheduleId, request.getScheduleDate());

        schedule.setScriptId(request.getScriptId());
        schedule.setScheduleDate(request.getScheduleDate());
        schedule.setStartTime(request.getStartTime());
        schedule.setEndTime(request.getEndTime());
        schedule.setPlayerCount(request.getPlayerCount());
        schedule.setLeadDmId(request.getLeadDmId());
        schedule.setSupportDmIds(ScheduleResponse.toIdString(request.getSupportDmIds()));
        schedule.setCameoDmIds(ScheduleResponse.toIdString(request.getCameoDmIds()));
        schedule.setRoomName(request.getRoomName());
        schedule.setIsNightShift(request.getIsNightShift() != null ? request.getIsNightShift() : 0);
        schedule.setRemark(request.getRemark());
        schedule.setUpdatedAt(LocalDateTime.now());

        // 重新计算修仙补贴
        if (schedule.getIsNightShift() == 1) {
            schedule.setNightExtra(calculateNightExtra(schedule.getStoreId(),
                    request.getScheduleDate(), request.getStartTime(), request.getEndTime()));
        } else {
            schedule.setNightExtra(null);
        }

        scheduleMapper.updateById(schedule);

        // 更新角色分配
        if (request.getCharacterAssignments() != null) {
            // 软删除旧的分配
            LambdaQueryWrapper<ScheduleCharacterAssignment> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(ScheduleCharacterAssignment::getScheduleId, scheduleId);
            scheduleCharacterAssignmentMapper.delete(delWrapper);
            if (!request.getCharacterAssignments().isEmpty()) {
                syncCharacterAssignments(scheduleId, request.getCharacterAssignments());
            }
        }

        return toResponse(schedule);
    }

    @Override
    @Transactional
    public void delete(Long scheduleId) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        scheduleMapper.deleteById(scheduleId);
    }

    @Override
    public Page<ScheduleResponse> list(Integer page, Integer size, LocalDate startDate, LocalDate endDate) {
        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        if (startDate != null) {
            wrapper.ge(Schedule::getScheduleDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(Schedule::getScheduleDate, endDate);
        }
        wrapper.orderByDesc(Schedule::getScheduleDate)
                .orderByAsc(Schedule::getStartTime);

        Page<Schedule> pg = new Page<>(page, size);
        Page<Schedule> result = scheduleMapper.selectPage(pg, wrapper);

        List<ScheduleResponse> records = result.getRecords().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());

        Page<ScheduleResponse> responsePage = new Page<>(page, size, result.getTotal());
        responsePage.setRecords(records);
        return responsePage;
    }

    @Override
    public ScheduleResponse getById(Long scheduleId) {
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        return toResponse(schedule);
    }

    @Override
    public List<ScheduleResponse> calendar(int year, int month) {
        LocalDate firstDay = LocalDate.of(year, month, 1);
        LocalDate lastDay = firstDay.withDayOfMonth(firstDay.lengthOfMonth());

        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.between(Schedule::getScheduleDate, firstDay, lastDay)
                .orderByAsc(Schedule::getScheduleDate)
                .orderByAsc(Schedule::getStartTime);

        return scheduleMapper.selectList(wrapper).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // ========== 内部方法 ==========

    /**
     * 校验DM可用性，强制三条规则：
     * 1. DM 存在且未在该日期请假（status=ACTIVE）；
     * 2. 主角 DM 不可在同一日期、时间重叠的其他排班中再任主角（配角/客串时间灵活，允许同档）；
     * 3. 主角角色必须由具备该角色技能（DmSkill skillType=3, characterId 匹配）的 DM 担任
     *    （当该角色完全没有任何技能记录时，认为门店未配置技能，放行）。
     */
    private void validateDmsAvailable(ScheduleCreateRequest request, Long excludeScheduleId, LocalDate scheduleDate) {
        // 收集所有涉及到的DM ID
        Set<Long> dmIds = new LinkedHashSet<>();
        if (request.getLeadDmId() != null) {
            dmIds.add(request.getLeadDmId());
        }
        if (request.getSupportDmIds() != null) {
            dmIds.addAll(request.getSupportDmIds());
        }
        if (request.getCameoDmIds() != null) {
            dmIds.addAll(request.getCameoDmIds());
        }
        // 同时从角色分配中收集 DM ID，确保所有 DM 都经过存在性与请假校验
        if (request.getCharacterAssignments() != null) {
            for (CharacterAssignmentItem item : request.getCharacterAssignments()) {
                if (item.getDmId() != null) {
                    dmIds.add(item.getDmId());
                }
            }
        }
        dmIds.remove(null);
        if (dmIds.isEmpty()) {
            return;
        }

        // 1. 校验DM是否存在
        Map<Long, DmStaff> dmMap = dmStaffMapper.selectBatchIds(dmIds).stream()
                .collect(Collectors.toMap(DmStaff::getDmId, d -> d, (a, b) -> a));
        for (Long dmId : dmIds) {
            if (!dmMap.containsKey(dmId)) {
                throw new BusinessException(ErrorCode.DM_NOT_FOUND.getCode(),
                        "DM(ID=" + dmId + ")不存在");
            }
        }

        // 2. 检查DM是否在请假中（生效中的请假且日期覆盖排班日期）
        LambdaQueryWrapper<LeaveRecord> leaveWrapper = new LambdaQueryWrapper<>();
        leaveWrapper.in(LeaveRecord::getDmId, dmIds)
                .eq(LeaveRecord::getStatus, LeaveStatusEnum.ACTIVE.getCode())
                .le(LeaveRecord::getStartDate, scheduleDate)
                .ge(LeaveRecord::getEndDate, scheduleDate);
        List<LeaveRecord> leaves = leaveRecordMapper.selectList(leaveWrapper);
        if (!leaves.isEmpty()) {
            LeaveRecord lv = leaves.get(0);
            DmStaff onLeave = dmMap.get(lv.getDmId());
            String name = onLeave != null ? onLeave.getName() : "DM" + lv.getDmId();
            throw new BusinessException(ErrorCode.DM_ON_LEAVE.getCode(),
                    name + " 在 " + scheduleDate + " 已请假，不可排班");
        }

        // 3. 主角技能匹配 + 收集主角DM
        boolean hasCharAssignments = request.getCharacterAssignments() != null
                && !request.getCharacterAssignments().isEmpty();
        Set<Long> majorDmIds = new LinkedHashSet<>();
        if (hasCharAssignments) {
            Set<Long> assignedCharIds = request.getCharacterAssignments().stream()
                    .map(CharacterAssignmentItem::getCharacterId).collect(Collectors.toSet());
            List<ScriptCharacter> chars = scriptCharacterMapper.selectBatchIds(assignedCharIds);
            Map<Long, ScriptCharacter> charMap = chars.stream()
                    .collect(Collectors.toMap(ScriptCharacter::getCharacterId, c -> c, (a, b) -> a));

            for (CharacterAssignmentItem a : request.getCharacterAssignments()) {
                if (a.getDmId() == null) {
                    continue;
                }
                ScriptCharacter sc = charMap.get(a.getCharacterId());
                if (sc == null || sc.getRoleType() == null || sc.getRoleType() != 1) {
                    continue;
                }
                // 同一 DM 不可在同一排班中担任多个主角角色
                if (!majorDmIds.add(a.getDmId())) {
                    DmStaff d = dmMap.get(a.getDmId());
                    String name = d != null ? d.getName() : "DM" + a.getDmId();
                    throw new BusinessException(ErrorCode.MAJOR_ROLE_CONFLICT.getCode(),
                            name + " 不可在同一排班中担任多个主角角色");
                }

                // 技能匹配：若该角色已有任意DM技能记录，则当前DM必须具备该技能
                LambdaQueryWrapper<DmSkill> anySkillWrapper = new LambdaQueryWrapper<DmSkill>()
                        .eq(DmSkill::getSkillType, 3)
                        .eq(DmSkill::getCharacterId, a.getCharacterId());
                Long skillCount = dmSkillMapper.selectCount(anySkillWrapper);
                if (skillCount != null && skillCount > 0) {
                    LambdaQueryWrapper<DmSkill> dmSkillWrapper = new LambdaQueryWrapper<DmSkill>()
                            .eq(DmSkill::getSkillType, 3)
                            .eq(DmSkill::getCharacterId, a.getCharacterId())
                            .eq(DmSkill::getDmId, a.getDmId());
                    if (dmSkillMapper.selectCount(dmSkillWrapper) == 0) {
                        DmStaff d = dmMap.get(a.getDmId());
                        String name = d != null ? d.getName() : "DM" + a.getDmId();
                        throw new BusinessException(ErrorCode.DM_NOT_AVAILABLE.getCode(),
                                name + " 不具备角色「" + sc.getName() + "」的技能，不能担任主角");
                    }
                }
            }
        } else if (request.getLeadDmId() != null) {
            // 无角色分配的旧排班：leadDmId 视为主角
            majorDmIds.add(request.getLeadDmId());
        }

        // 4. 主角时段冲突：主角不可在同一日期、时间重叠的其他排班中再任主角
        for (Long dmId : majorDmIds) {
            if (hasMajorRoleScheduleConflict(dmId, scheduleDate,
                    request.getStartTime(), request.getEndTime(), excludeScheduleId)) {
                DmStaff d = dmMap.get(dmId);
                String name = d != null ? d.getName() : "DM" + dmId;
                throw new BusinessException(ErrorCode.MAJOR_ROLE_CONFLICT.getCode(),
                        name + " 在 " + scheduleDate + " " + request.getStartTime()
                                + "-" + request.getEndTime() + " 已有主角排班，主角不可同时段兼任");
            }
        }
    }

    /**
     * 判断某DM在指定日期、时段是否已在其他排班中担任主角。
     * 同时兼容角色分配表（role_type=1）与遗留 leadDmId 两种记录方式。
     */
    private boolean hasMajorRoleScheduleConflict(Long dmId, LocalDate scheduleDate,
                                                 LocalTime startTime, LocalTime endTime,
                                                 Long excludeScheduleId) {
        List<Integer> activeStatuses = List.of(
                ScheduleStatusEnum.DRAFT.getCode(),
                ScheduleStatusEnum.PUBLISHED.getCode(),
                ScheduleStatusEnum.IN_PROGRESS.getCode(),
                ScheduleStatusEnum.COMPLETED.getCode()
        );
        LambdaQueryWrapper<Schedule> w = new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getScheduleDate, scheduleDate)
                .in(Schedule::getStatus, activeStatuses)
                .lt(Schedule::getStartTime, endTime)
                .gt(Schedule::getEndTime, startTime);
        if (excludeScheduleId != null) {
            w.ne(Schedule::getScheduleId, excludeScheduleId);
        }
        List<Schedule> sameDate = scheduleMapper.selectList(w);
        for (Schedule s : sameDate) {
            // 遗留 leadDmId 命中
            if (dmId.equals(s.getLeadDmId())) {
                return true;
            }
            // 角色分配表命中（role_type=1）
            LambdaQueryWrapper<ScheduleCharacterAssignment> aw = new LambdaQueryWrapper<ScheduleCharacterAssignment>()
                    .eq(ScheduleCharacterAssignment::getScheduleId, s.getScheduleId());
            List<ScheduleCharacterAssignment> assigns = scheduleCharacterAssignmentMapper.selectList(aw);
            if (assigns.isEmpty()) {
                continue;
            }
            Set<Long> cIds = assigns.stream()
                    .map(ScheduleCharacterAssignment::getCharacterId).collect(Collectors.toSet());
            Set<Long> leadCharIds = scriptCharacterMapper.selectBatchIds(cIds).stream()
                    .filter(c -> c.getRoleType() != null && c.getRoleType() == 1)
                    .map(ScriptCharacter::getCharacterId).collect(Collectors.toSet());
            for (ScheduleCharacterAssignment a : assigns) {
                if (dmId.equals(a.getDmId()) && leadCharIds.contains(a.getCharacterId())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 计算修仙（跨夜）补贴金额。
     * 优先使用覆盖规则，否则使用常规配置。返回金额单位为分。
     */
    private int calculateNightExtra(Long storeId, LocalDate scheduleDate, LocalTime startTime, LocalTime endTime) {
        // 检查当天是否有覆盖规则
        NightShiftOverride override = findOverride(storeId, scheduleDate);
        if (override != null) {
            return matchTier(startTime, endTime, override.getTier1Amount(),
                    override.getTier2Amount(), override.getTier3Amount());
        }

        // 使用常规配置
        NightShiftConfig config = findConfig(storeId);
        if (config == null) {
            return 0;
        }
        return matchTier(startTime, endTime, config.getTier1Amount(),
                config.getTier2Amount(), config.getTier3Amount());
    }

    private NightShiftOverride findOverride(Long storeId, LocalDate date) {
        LambdaQueryWrapper<NightShiftOverride> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NightShiftOverride::getStoreId, storeId)
                .eq(NightShiftOverride::getOverrideDate, date);
        return nightShiftOverrideMapper.selectOne(wrapper);
    }

    private NightShiftConfig findConfig(Long storeId) {
        LambdaQueryWrapper<NightShiftConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NightShiftConfig::getStoreId, storeId);
        return nightShiftConfigMapper.selectOne(wrapper);
    }

    /**
     * 简单按结束时间进行分档匹配：三档按金额高低排序，结束时间越晚补贴越高。
     * 实际业务中判断逻辑较复杂，这里使用场次跨度来选择最高档位。
     */
    private int matchTier(LocalTime start, LocalTime end,
                          Integer t1, Integer t2, Integer t3) {
        // 计算跨越的小时数
        int durationMinutes = (end.getHour() * 60 + end.getMinute())
                - (start.getHour() * 60 + start.getMinute());
        if (durationMinutes < 0) {
            durationMinutes += 24 * 60; // 跨午夜
        }

        // 简化分档: 根据夜班结束时间落在的时段
        // tier1: 午夜前结束; tier2: 凌晨2点前; tier3: 凌晨2点后
        if (end.isBefore(LocalTime.of(0, 0)) && end.isAfter(LocalTime.of(6, 0))) {
            return t1 != null ? t1 : 0;
        }
        if (end.isBefore(LocalTime.of(2, 0)) || end.isAfter(LocalTime.of(0, 0))) {
            return t2 != null ? t2 : (t1 != null ? t1 : 0);
        }
        return t3 != null ? t3 : (t2 != null ? t2 : (t1 != null ? t1 : 0));
    }

    /**
     * 将Schedule实体转为响应DTO，同时填充剧本名和DM名称
     */
    private ScheduleResponse toResponse(Schedule schedule) {
        ScheduleResponse rsp = new ScheduleResponse();
        rsp.setScheduleId(schedule.getScheduleId());
        rsp.setStoreId(schedule.getStoreId());
        rsp.setScriptId(schedule.getScriptId());
        rsp.setScheduleDate(schedule.getScheduleDate());
        rsp.setStartTime(schedule.getStartTime());
        rsp.setEndTime(schedule.getEndTime());
        rsp.setPlayerCount(schedule.getPlayerCount());
        rsp.setLeadDmId(schedule.getLeadDmId());
        rsp.setRoomName(schedule.getRoomName());
        rsp.setIsNightShift(schedule.getIsNightShift());
        rsp.setNightExtra(ScheduleResponse.formatNightExtra(schedule.getNightExtra()));
        rsp.setActualEndTime(schedule.getActualEndTime());
        rsp.setStatus(schedule.getStatus());
        rsp.setRemark(schedule.getRemark());
        rsp.setCreatedBy(schedule.getCreatedBy());
        rsp.setCreatedAt(schedule.getCreatedAt());
        rsp.setUpdatedAt(schedule.getUpdatedAt());

        // 状态名称
        ScheduleStatusEnum statusEnum = getByCode(ScheduleStatusEnum.values(), schedule.getStatus());
        if (statusEnum != null) {
            rsp.setStatusName(statusEnum.getName());
        }

        // 剧本名称
        if (schedule.getScriptId() != null) {
            Script script = scriptMapper.selectById(schedule.getScriptId());
            rsp.setScriptName(script != null ? script.getName() : null);
        }

        // 主带DM名称
        if (schedule.getLeadDmId() != null) {
            DmStaff lead = dmStaffMapper.selectById(schedule.getLeadDmId());
            rsp.setLeadDmName(lead != null ? lead.getName() : null);
        }

        // 辅带DM名称
        List<Long> supportIds = ScheduleResponse.parseIdList(schedule.getSupportDmIds());
        rsp.setSupportDmNames(resolveDmNames(supportIds));

        // 串场DM名称
        List<Long> cameoIds = ScheduleResponse.parseIdList(schedule.getCameoDmIds());
        rsp.setCameoDmNames(resolveDmNames(cameoIds));

        // 角色分配详情
        loadCharacterAssignments(rsp, schedule.getScheduleId());

        return rsp;
    }

    private List<String> resolveDmNames(List<Long> dmIds) {
        if (dmIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<DmStaff> staffList = dmStaffMapper.selectBatchIds(dmIds);
        Map<Long, String> idToName = staffList.stream()
                .collect(Collectors.toMap(DmStaff::getDmId, DmStaff::getName, (a, b) -> a));
        return dmIds.stream()
                .map(id -> idToName.getOrDefault(id, "DM" + id))
                .collect(Collectors.toList());
    }

    private Long getCurrentStoreId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            return null;
        }
        SysUser user = sysUserMapper.selectById(userId);
        return user != null ? user.getStoreId() : null;
    }

    private static ScheduleStatusEnum getByCode(ScheduleStatusEnum[] values, Integer code) {
        if (code == null) return null;
        for (ScheduleStatusEnum e : values) {
            if (e.getCode() == code) return e;
        }
        return null;
    }

    private void validateLeadCharactersAssigned(Long scriptId, List<CharacterAssignmentItem> assignments) {
        LambdaQueryWrapper<ScriptCharacter> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScriptCharacter::getScriptId, scriptId)
                .eq(ScriptCharacter::getRoleType, 1);
        List<ScriptCharacter> leadChars = scriptCharacterMapper.selectList(wrapper);

        Set<Long> assignedCharIds = assignments.stream()
                .map(CharacterAssignmentItem::getCharacterId)
                .collect(Collectors.toSet());

        for (ScriptCharacter lc : leadChars) {
            if (!assignedCharIds.contains(lc.getCharacterId())) {
                throw new BusinessException(ErrorCode.CHARACTER_ASSIGNMENT_REQUIRED.getCode(),
                        "主角角色「" + lc.getName() + "」必须分配DM");
            }
        }
    }

    private void deriveDmFieldsFromAssignments(ScheduleCreateRequest request) {
        // 加载所有角色以确定角色类型
        Set<Long> characterIds = request.getCharacterAssignments().stream()
                .map(CharacterAssignmentItem::getCharacterId)
                .collect(Collectors.toSet());
        List<ScriptCharacter> characters = scriptCharacterMapper.selectBatchIds(characterIds);

        List<Long> leadDmIds = new ArrayList<>();
        List<Long> supportDmIds = new ArrayList<>();
        List<Long> cameoDmIds = new ArrayList<>();

        for (CharacterAssignmentItem assignment : request.getCharacterAssignments()) {
            ScriptCharacter sc = characters.stream()
                    .filter(c -> c.getCharacterId().equals(assignment.getCharacterId()))
                    .findFirst().orElse(null);
            int roleType = sc != null ? sc.getRoleType() : 1;

            if (roleType == 1) {
                leadDmIds.add(assignment.getDmId());
            } else if (roleType == 2) {
                supportDmIds.add(assignment.getDmId());
            } else {
                cameoDmIds.add(assignment.getDmId());
            }
        }

        request.setLeadDmId(leadDmIds.isEmpty() ? null : leadDmIds.get(0));
        request.setSupportDmIds(supportDmIds.isEmpty() ? null : supportDmIds);
        request.setCameoDmIds(cameoDmIds.isEmpty() ? null : cameoDmIds);
    }

    private void syncCharacterAssignments(Long scheduleId, List<CharacterAssignmentItem> assignments) {
        for (CharacterAssignmentItem item : assignments) {
            ScheduleCharacterAssignment sca = new ScheduleCharacterAssignment();
            sca.setAssignmentId(snowflakeIdUtil.nextId());
            sca.setScheduleId(scheduleId);
            sca.setCharacterId(item.getCharacterId());
            sca.setDmId(item.getDmId());
            sca.setCreatedAt(LocalDateTime.now());
            sca.setUpdatedAt(LocalDateTime.now());
            scheduleCharacterAssignmentMapper.insert(sca);
        }
    }

    private void loadCharacterAssignments(ScheduleResponse rsp, Long scheduleId) {
        LambdaQueryWrapper<ScheduleCharacterAssignment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ScheduleCharacterAssignment::getScheduleId, scheduleId);
        List<ScheduleCharacterAssignment> assignments = scheduleCharacterAssignmentMapper.selectList(wrapper);

        if (assignments.isEmpty()) {
            rsp.setCharacterAssignments(Collections.emptyList());
            return;
        }

        Set<Long> charIds = assignments.stream()
                .map(ScheduleCharacterAssignment::getCharacterId).collect(Collectors.toSet());
        Set<Long> dmIds = assignments.stream()
                .map(ScheduleCharacterAssignment::getDmId).collect(Collectors.toSet());

        Map<Long, ScriptCharacter> charMap = scriptCharacterMapper.selectBatchIds(charIds).stream()
                .collect(Collectors.toMap(ScriptCharacter::getCharacterId, c -> c));
        Map<Long, String> dmNameMap = dmStaffMapper.selectBatchIds(dmIds).stream()
                .collect(Collectors.toMap(DmStaff::getDmId, DmStaff::getName));

        rsp.setCharacterAssignments(assignments.stream().map(a -> {
            ScheduleResponse.CharacterAssignmentDetail detail = new ScheduleResponse.CharacterAssignmentDetail();
            detail.setCharacterId(a.getCharacterId());
            detail.setDmId(a.getDmId());
            ScriptCharacter sc = charMap.get(a.getCharacterId());
            if (sc != null) {
                detail.setCharacterName(sc.getName());
                detail.setRoleType(sc.getRoleType());
            }
            detail.setDmName(dmNameMap.getOrDefault(a.getDmId(), ""));
            return detail;
        }).collect(Collectors.toList()));
    }

    @Override
    public List<CharacterAvailableDmsResponse> getAvailableDms(Long scriptId, LocalDate scheduleDate,
                                                                LocalTime startTime, LocalTime endTime,
                                                                Long excludeScheduleId) {
        // 加载该剧本的所有主角角色
        LambdaQueryWrapper<ScriptCharacter> charWrapper = new LambdaQueryWrapper<>();
        charWrapper.eq(ScriptCharacter::getScriptId, scriptId)
                .eq(ScriptCharacter::getRoleType, 1)
                .orderByAsc(ScriptCharacter::getSortOrder);
        List<ScriptCharacter> leadCharacters = scriptCharacterMapper.selectList(charWrapper);

        if (leadCharacters.isEmpty()) {
            return Collections.emptyList();
        }

        // 加载所有在职DM（用于回退逻辑）
        LambdaQueryWrapper<DmStaff> dmWrapper = new LambdaQueryWrapper<>();
        dmWrapper.eq(DmStaff::getStatus, 1);
        List<DmStaff> allDms = dmStaffMapper.selectList(dmWrapper);

        List<CharacterAvailableDmsResponse> result = new ArrayList<>();
        for (ScriptCharacter character : leadCharacters) {
            CharacterAvailableDmsResponse charDms = new CharacterAvailableDmsResponse();
            charDms.setCharacterId(character.getCharacterId());
            charDms.setCharacterName(character.getName());
            charDms.setRoleType(character.getRoleType());

            // 查找会这个角色的DM
            LambdaQueryWrapper<DmSkill> skillWrapper = new LambdaQueryWrapper<>();
            skillWrapper.eq(DmSkill::getSkillType, 3)
                    .eq(DmSkill::getCharacterId, character.getCharacterId());
            List<DmSkill> skills = dmSkillMapper.selectList(skillWrapper);

            List<AvailableDmResponse> availableDms;
            if (!skills.isEmpty()) {
                Set<Long> skilledDmIds = skills.stream().map(DmSkill::getDmId).collect(Collectors.toSet());
                Map<Long, Integer> proficiencyMap = skills.stream()
                        .collect(Collectors.toMap(DmSkill::getDmId, DmSkill::getProficiency, (a, b) -> a));

                List<DmStaff> skilledDms = dmStaffMapper.selectBatchIds(skilledDmIds).stream()
                        .filter(d -> d.getStatus() == 1)
                        .collect(Collectors.toList());

                availableDms = skilledDms.stream().map(dm -> {
                    AvailableDmResponse ad = new AvailableDmResponse();
                    ad.setDmId(dm.getDmId());
                    ad.setDmName(dm.getName());
                    ad.setProficiency(proficiencyMap.get(dm.getDmId()));
                    ad.setHasConflict(hasMajorRoleConflict(dm.getDmId(), scheduleDate, startTime, endTime, excludeScheduleId));
                    return ad;
                }).collect(Collectors.toList());
            } else {
                // 没有角色技能记录，返回所有在职DM（无熟练度）
                availableDms = allDms.stream().map(dm -> {
                    AvailableDmResponse ad = new AvailableDmResponse();
                    ad.setDmId(dm.getDmId());
                    ad.setDmName(dm.getName());
                    ad.setProficiency(null);
                    ad.setHasConflict(hasMajorRoleConflict(dm.getDmId(), scheduleDate, startTime, endTime, excludeScheduleId));
                    return ad;
                }).collect(Collectors.toList());
            }

            charDms.setAvailableDms(availableDms);
            result.add(charDms);
        }
        return result;
    }

    private boolean hasMajorRoleConflict(Long dmId, LocalDate scheduleDate, LocalTime startTime,
                                         LocalTime endTime, Long excludeScheduleId) {
        // 请假校验：生效中的请假
        LambdaQueryWrapper<LeaveRecord> leaveWrapper = new LambdaQueryWrapper<>();
        leaveWrapper.eq(LeaveRecord::getDmId, dmId)
                .eq(LeaveRecord::getStatus, LeaveStatusEnum.ACTIVE.getCode())
                .le(LeaveRecord::getStartDate, scheduleDate)
                .ge(LeaveRecord::getEndDate, scheduleDate);
        if (leaveRecordMapper.selectCount(leaveWrapper) > 0) {
            return true;
        }

        // 主角时段冲突（兼容角色分配表与遗留 leadDmId）
        return hasMajorRoleScheduleConflict(dmId, scheduleDate, startTime, endTime, excludeScheduleId);
    }
}
