package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.NightTierRow;
import com.dmstore.dto.request.ActualEndRequest;
import com.dmstore.dto.request.CharacterAssignmentItem;
import com.dmstore.dto.request.NightPreviewRequest;
import com.dmstore.dto.request.ScheduleCreateRequest;
import com.dmstore.dto.response.AvailableDmResponse;
import com.dmstore.dto.response.CharacterAvailableDmsResponse;
import com.dmstore.dto.response.NightSummaryResponse;
import com.dmstore.dto.response.ScheduleResponse;
import com.dmstore.entity.DmSkill;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.LeaveRecord;
import com.dmstore.entity.Payslip;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.ScheduleCharacterAssignment;
import com.dmstore.entity.ScheduleEndLog;
import com.dmstore.entity.Script;
import com.dmstore.entity.ScriptCharacter;
import com.dmstore.enums.LeaveStatusEnum;
import com.dmstore.enums.PayslipStatusEnum;
import com.dmstore.enums.ScheduleStatusEnum;
import com.dmstore.enums.ScriptStatusEnum;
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
import com.dmstore.service.ScheduleService;
import com.dmstore.service.support.DmSkillMatcher;
import com.dmstore.service.support.LeaveTimeSupport;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.service.support.NightRuleSnapshot;
import com.dmstore.service.support.NightTierCalculator;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScheduleServiceImpl implements ScheduleService {

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ScheduleMapper scheduleMapper;
    private final ScheduleCharacterAssignmentMapper assignmentMapper;
    private final ScheduleEndLogMapper scheduleEndLogMapper;
    private final DmStaffMapper dmStaffMapper;
    private final ScriptMapper scriptMapper;
    private final ScriptCharacterMapper scriptCharacterMapper;
    private final LeaveRecordMapper leaveRecordMapper;
    private final DmSkillMapper dmSkillMapper;
    private final ScriptNightTierMapper scriptNightTierMapper;
    private final SeatLockRecordMapper seatLockRecordMapper;
    private final StoreMapper storeMapper;
    private final PayslipMapper payslipMapper;
    private final PayrollService payrollService;
    private final NightAllowanceCalculator calculator;
    private final NightTierCalculator nightTierCalculator;
    private final DmSkillMatcher dmSkillMatcher;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;
    private final Clock clock;

    // ========== 创建 ==========

    @Override
    @Transactional
    public ScheduleResponse create(ScheduleCreateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);

        Script script = requireSchedulableScript(storeId, request.getScriptId(), request.getScriptVersion());
        Map<Long, ScriptCharacter> charMap = loadScriptCharacters(storeId, script.getScriptId());
        NightRuleSnapshot snapshot = resolveEffectiveSnapshot(storeId, script, request.getScheduleDate());
        LocalDateTime endsAt = LocalDateTime.of(request.getEndDate(), request.getEndTime());
        LocalDateTime startsAt = LocalDateTime.of(request.getScheduleDate(), request.getStartTime());
        Validated validated = validateRequest(request, storeId, script, charMap, startsAt, endsAt, null);

        LocalDateTime now = LocalDateTime.now(clock);
        Long scheduleId = snowflakeIdUtil.nextId();

        List<ScheduleCharacterAssignment> newAssignments = new ArrayList<>();
        for (CharacterAssignmentItem item : request.getCharacterAssignments()) {
            ScriptCharacter sc = charMap.get(item.getCharacterId());
            newAssignments.add(buildAssignmentFromCharacter(storeId, scheduleId, script.getScriptId(),
                    sc, item.getDmId(), now));
        }
        NightCalc night = computeNight(snapshot, endsAt, eligibleDmIds(newAssignments));

        Set<Long> newDmIds = newAssignments.stream().map(ScheduleCharacterAssignment::getDmId)
                .collect(Collectors.toSet());
        String month = YearMonth.from(request.getScheduleDate()).toString();
        List<Payslip> affected = loadAffectedPayslips(storeId, newDmIds, Set.of(month));
        rejectIfLocked(storeId, affected, "创建排班");

        Schedule schedule = new Schedule();
        schedule.setScheduleId(scheduleId);
        schedule.setStoreId(storeId);
        schedule.setScriptId(script.getScriptId());
        schedule.setScheduleDate(request.getScheduleDate());
        schedule.setStartTime(request.getStartTime());
        schedule.setEndDate(request.getEndDate());
        schedule.setEndTime(request.getEndTime());
        schedule.setActualEndAt(null);
        schedule.setPlayerCount(request.getPlayerCount());
        schedule.setRoomName(validated.roomName);
        schedule.setScriptNameSnapshot(script.getName());
        schedule.setNightRuleSnapshot(calculator.serialize(snapshot));
        schedule.setIsNightShift(night.tier != null ? 1 : 0);
        schedule.setNightTier(night.tier);
        schedule.setNightPoolCents(night.pool);
        schedule.setNightRecipientCount(night.recipientCount);
        schedule.setNightExtra(night.distributed);
        schedule.setStatus(ScheduleStatusEnum.PUBLISHED.getCode());
        schedule.setRemark(request.getRemark());
        schedule.setRowVersion(0);
        schedule.setCreatedBy(securityUtil.getCurrentUserId());
        schedule.setCreatedAt(now);
        schedule.setUpdatedAt(now);
        scheduleMapper.insert(schedule);

        for (ScheduleCharacterAssignment a : newAssignments) {
            a.setAssignmentId(snowflakeIdUtil.nextId());
            assignmentMapper.insert(a);
        }
        // 逾期补建且已到期：触发受影响草稿重算
        if (!endsAt.isAfter(now)) {
            refreshDraftPayslips(storeId, affected);
        }
        return getById(scheduleId);
    }

    // ========== 更新 ==========

    @Override
    @Transactional
    public ScheduleResponse update(Long scheduleId, ScheduleCreateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Schedule schedule = scheduleMapper.lockById(storeId, scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        if (Objects.equals(schedule.getStatus(), ScheduleStatusEnum.CANCELLED.getCode())) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "已取消排班不可编辑");
        }
        if (request.getRowVersion() == null || !request.getRowVersion().equals(schedule.getRowVersion())) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "排班已被修改，请刷新后重试（当前版本：" + schedule.getRowVersion() + "）");
        }

        Script script = requireSchedulableScript(storeId, request.getScriptId(), request.getScriptVersion());
        Map<Long, ScriptCharacter> charMap = loadScriptCharacters(storeId, script.getScriptId());
        LocalDateTime startsAt = LocalDateTime.of(request.getScheduleDate(), request.getStartTime());
        LocalDateTime endsAt = LocalDateTime.of(request.getEndDate(), request.getEndTime());
        Validated validated = validateRequest(request, storeId, script, charMap, startsAt, endsAt, scheduleId);

        boolean scriptChanged = !Objects.equals(schedule.getScriptId(), request.getScriptId());
        boolean dateChanged = !Objects.equals(schedule.getScheduleDate(), request.getScheduleDate());
        String ruleJson;
        NightRuleSnapshot snapshot;
        if (scriptChanged || dateChanged || !StringUtils.hasText(schedule.getNightRuleSnapshot())) {
            snapshot = resolveEffectiveSnapshot(storeId, script, request.getScheduleDate());
            ruleJson = calculator.serialize(snapshot);
        } else {
            ruleJson = schedule.getNightRuleSnapshot();
            snapshot = calculator.deserialize(ruleJson);
        }

        List<ScheduleCharacterAssignment> oldActive = loadActiveAssignments(storeId, scheduleId);
        Map<Long, ScheduleCharacterAssignment> oldByChar = oldActive.stream()
                .collect(Collectors.toMap(ScheduleCharacterAssignment::getCharacterId, a -> a, (a, b) -> a));

        LocalDateTime now = LocalDateTime.now(clock);
        List<ScheduleCharacterAssignment> keep = new ArrayList<>();
        List<ScheduleCharacterAssignment> toInsert = new ArrayList<>();
        Set<Long> oldIdsToDelete = new LinkedHashSet<>();
        boolean assignmentChanged = false;
        Set<Long> requestedCharIds = request.getCharacterAssignments().stream()
                .map(CharacterAssignmentItem::getCharacterId).collect(Collectors.toSet());

        if (scriptChanged) {
            assignmentChanged = true;
            for (ScheduleCharacterAssignment old : oldActive) {
                oldIdsToDelete.add(old.getAssignmentId());
            }
            for (CharacterAssignmentItem item : request.getCharacterAssignments()) {
                ScriptCharacter sc = charMap.get(item.getCharacterId());
                toInsert.add(buildAssignmentFromCharacter(storeId, scheduleId, script.getScriptId(),
                        sc, item.getDmId(), now));
            }
        } else {
            for (CharacterAssignmentItem item : request.getCharacterAssignments()) {
                ScheduleCharacterAssignment old = oldByChar.get(item.getCharacterId());
                if (old != null && Objects.equals(old.getDmId(), item.getDmId())) {
                    keep.add(old);
                } else {
                    assignmentChanged = true;
                    if (old != null) {
                        oldIdsToDelete.add(old.getAssignmentId());
                        ScheduleCharacterAssignment replaced = new ScheduleCharacterAssignment();
                        replaced.setStoreId(storeId);
                        replaced.setScheduleId(scheduleId);
                        replaced.setScriptId(schedule.getScriptId());
                        replaced.setCharacterId(old.getCharacterId());
                        replaced.setDmId(item.getDmId());
                        replaced.setCharacterNameSnapshot(old.getCharacterNameSnapshot());
                        replaced.setRoleTypeSnapshot(old.getRoleTypeSnapshot());
                        replaced.setPayCentsSnapshot(old.getPayCentsSnapshot());
                        replaced.setNightEligibleSnapshot(old.getNightEligibleSnapshot());
                        replaced.setCreatedAt(now);
                        replaced.setUpdatedAt(now);
                        toInsert.add(replaced);
                    } else {
                        ScriptCharacter sc = charMap.get(item.getCharacterId());
                        toInsert.add(buildAssignmentFromCharacter(storeId, scheduleId,
                                script.getScriptId(), sc, item.getDmId(), now));
                    }
                }
            }
            for (ScheduleCharacterAssignment old : oldActive) {
                if (!requestedCharIds.contains(old.getCharacterId())) {
                    oldIdsToDelete.add(old.getAssignmentId());
                    assignmentChanged = true;
                }
            }
        }
        List<ScheduleCharacterAssignment> finalActive = new ArrayList<>(keep);
        finalActive.addAll(toInsert);

        LocalDateTime newActualEnd = schedule.getActualEndAt();
        if (newActualEnd != null && !newActualEnd.isAfter(startsAt)) {
            newActualEnd = null;
        }
        LocalDateTime effectiveEnd = newActualEnd != null ? newActualEnd : endsAt;
        NightCalc newNight = computeNight(snapshot, effectiveEnd, eligibleDmIds(finalActive));

        Set<Long> oldDmIds = oldActive.stream().map(ScheduleCharacterAssignment::getDmId)
                .collect(Collectors.toSet());
        Set<Long> newDmIds = finalActive.stream().map(ScheduleCharacterAssignment::getDmId)
                .collect(Collectors.toSet());
        Set<Long> affectedDmIds = new TreeSet<>(oldDmIds);
        affectedDmIds.addAll(newDmIds);
        Set<String> affectedMonths = new TreeSet<>();
        affectedMonths.add(YearMonth.from(schedule.getScheduleDate()).toString());
        affectedMonths.add(YearMonth.from(request.getScheduleDate()).toString());

        boolean payAffecting = scriptChanged || dateChanged || assignmentChanged
                || !Objects.equals(schedule.getNightPoolCents(), newNight.pool)
                || !Objects.equals(schedule.getNightTier(), newNight.tier)
                || !Objects.equals(schedule.getNightExtra(), newNight.distributed);

        List<Payslip> affectedPayslips = loadAffectedPayslips(storeId, affectedDmIds, affectedMonths);
        if (payAffecting) {
            rejectIfLocked(storeId, affectedPayslips, "修改排班");
        }

        int updated = scheduleMapper.update(null, new LambdaUpdateWrapper<Schedule>()
                .eq(Schedule::getScheduleId, scheduleId)
                .eq(Schedule::getStoreId, storeId)
                .eq(Schedule::getRowVersion, request.getRowVersion())
                .ne(Schedule::getStatus, ScheduleStatusEnum.CANCELLED.getCode())
                .set(Schedule::getScriptId, request.getScriptId())
                .set(Schedule::getScheduleDate, request.getScheduleDate())
                .set(Schedule::getStartTime, request.getStartTime())
                .set(Schedule::getEndDate, request.getEndDate())
                .set(Schedule::getEndTime, request.getEndTime())
                .set(Schedule::getActualEndAt, newActualEnd)
                .set(Schedule::getPlayerCount, request.getPlayerCount())
                .set(Schedule::getRoomName, validated.roomName)
                .set(scriptChanged, Schedule::getScriptNameSnapshot, script.getName())
                .set(Schedule::getNightRuleSnapshot, ruleJson)
                .set(Schedule::getIsNightShift, newNight.tier != null ? 1 : 0)
                .set(Schedule::getNightTier, newNight.tier)
                .set(Schedule::getNightPoolCents, newNight.pool)
                .set(Schedule::getNightRecipientCount, newNight.recipientCount)
                .set(Schedule::getNightExtra, newNight.distributed)
                .set(Schedule::getRemark, request.getRemark())
                .set(Schedule::getUpdatedAt, now)
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "排班已被修改，请刷新后重试");
        }

        for (Long id : oldIdsToDelete) {
            assignmentMapper.deleteById(id);
        }
        for (ScheduleCharacterAssignment a : toInsert) {
            a.setAssignmentId(snowflakeIdUtil.nextId());
            assignmentMapper.insert(a);
        }

        refreshDraftPayslips(storeId, affectedPayslips);
        return getById(scheduleId);
    }

    // ========== 删除 / 取消 ==========

    @Override
    @Transactional
    public void delete(Long scheduleId) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Schedule schedule = scheduleMapper.lockById(storeId, scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        ensureNoActiveSeatLocks(scheduleId);
        List<ScheduleCharacterAssignment> active = loadActiveAssignments(storeId, scheduleId);
        Set<Long> dmIds = active.stream().map(ScheduleCharacterAssignment::getDmId).collect(Collectors.toSet());
        String month = YearMonth.from(schedule.getScheduleDate()).toString();
        List<Payslip> affected = loadAffectedPayslips(storeId, dmIds, Set.of(month));
        rejectIfLocked(storeId, affected, "删除排班");

        scheduleMapper.deleteById(scheduleId);
        assignmentMapper.delete(new LambdaQueryWrapper<ScheduleCharacterAssignment>()
                .eq(ScheduleCharacterAssignment::getScheduleId, scheduleId));
        refreshDraftPayslips(storeId, affected);
    }

    @Override
    @Transactional
    public void cancel(Long scheduleId) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Schedule schedule = scheduleMapper.lockById(storeId, scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        if (Objects.equals(schedule.getStatus(), ScheduleStatusEnum.CANCELLED.getCode())) {
            return;
        }
        ensureNoActiveSeatLocks(scheduleId);
        List<ScheduleCharacterAssignment> active = loadActiveAssignments(storeId, scheduleId);
        Set<Long> dmIds = active.stream().map(ScheduleCharacterAssignment::getDmId).collect(Collectors.toSet());
        String month = YearMonth.from(schedule.getScheduleDate()).toString();
        List<Payslip> affected = loadAffectedPayslips(storeId, dmIds, Set.of(month));
        rejectIfLocked(storeId, affected, "取消排班");

        int updated = scheduleMapper.update(null, new LambdaUpdateWrapper<Schedule>()
                .eq(Schedule::getScheduleId, scheduleId)
                .eq(Schedule::getStoreId, storeId)
                .eq(Schedule::getRowVersion, schedule.getRowVersion())
                .ne(Schedule::getStatus, ScheduleStatusEnum.CANCELLED.getCode())
                .set(Schedule::getStatus, ScheduleStatusEnum.CANCELLED.getCode())
                .set(Schedule::getUpdatedAt, LocalDateTime.now(clock))
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "排班已被修改，请刷新后重试");
        }
        refreshDraftPayslips(storeId, affected);
    }

    // ========== 查询 ==========

    @Override
    public Page<ScheduleResponse> list(Integer page, Integer size, LocalDate startDate,
                                       LocalDate endDate, Long dmId) {
        Long storeId = securityUtil.getCurrentStoreId();
        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Schedule::getStoreId, storeId);
        if (startDate != null) {
            wrapper.ge(Schedule::getScheduleDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(Schedule::getScheduleDate, endDate);
        }
        if (dmId != null) {
            wrapper.exists("SELECT 1 FROM schedule_character_assignment a " +
                    "WHERE a.schedule_id = `schedule`.schedule_id AND a.store_id = `schedule`.store_id " +
                    "AND a.dm_id = {0} AND a.deleted = 0", dmId);
        }
        wrapper.orderByDesc(Schedule::getScheduleDate).orderByAsc(Schedule::getStartTime);

        Page<Schedule> pg = new Page<>(page, size);
        Page<Schedule> result = scheduleMapper.selectPage(pg, wrapper);
        List<ScheduleResponse> records = toResponses(result.getRecords());
        Page<ScheduleResponse> responsePage = new Page<>(page, size, result.getTotal());
        responsePage.setRecords(records);
        return responsePage;
    }

    @Override
    public ScheduleResponse getById(Long scheduleId) {
        Long storeId = securityUtil.getCurrentStoreId();
        Schedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null || !Objects.equals(schedule.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        return toResponses(List.of(schedule)).get(0);
    }

    @Override
    public List<ScheduleResponse> calendar(int year, int month) {
        Long storeId = securityUtil.getCurrentStoreId();
        LocalDate monthStart = LocalDate.of(year, month, 1);
        LocalDate nextMonthStart = monthStart.plusMonths(1);
        LambdaQueryWrapper<Schedule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Schedule::getStoreId, storeId)
                .apply("starts_at < {0} AND ends_at > {1}",
                        nextMonthStart.atStartOfDay(), monthStart.atStartOfDay())
                .orderByAsc(Schedule::getScheduleDate)
                .orderByAsc(Schedule::getStartTime);
        List<Schedule> rows = scheduleMapper.selectList(wrapper);
        Map<Long, Schedule> dedup = new LinkedHashMap<>();
        for (Schedule s : rows) {
            dedup.putIfAbsent(s.getScheduleId(), s);
        }
        return toResponses(new ArrayList<>(dedup.values()));
    }

    // ========== 候选 DM ==========

    @Override
    public List<CharacterAvailableDmsResponse> getAvailableDms(Long scriptId, LocalDate scheduleDate,
                                                                LocalTime startTime, LocalDate endDate,
                                                                LocalTime endTime, Long excludeScheduleId) {
        Long storeId = securityUtil.getCurrentStoreId();
        Script script = scriptMapper.selectById(scriptId);
        if (script == null || !Objects.equals(script.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        List<ScriptCharacter> chars = scriptCharacterMapper.selectList(
                new LambdaQueryWrapper<ScriptCharacter>()
                        .eq(ScriptCharacter::getScriptId, scriptId)
                        .eq(ScriptCharacter::getStoreId, storeId)
                        .orderByAsc(ScriptCharacter::getSortOrder)
                        .orderByAsc(ScriptCharacter::getCharacterId));
        if (chars.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDate effectiveEndDate = endDate != null ? endDate : scheduleDate;
        LocalDateTime startsAt = LocalDateTime.of(scheduleDate, startTime);
        LocalDateTime endsAt = LocalDateTime.of(effectiveEndDate, endTime);
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "结束时间必须晚于开始时间");
        }

        // 本店在职且符合在职日期边界的 DM（与保存校验共用同一判定）
        List<DmStaff> activeDms = loadEmployedDms(storeId, scheduleDate);
        Map<Long, DmStaff> activeDmMap = activeDms.stream()
                .collect(Collectors.toMap(DmStaff::getDmId, d -> d, (a, b) -> a));
        Set<Long> activeDmIds = activeDmMap.keySet();

        // 主角资格：整本（类型 2）与具体角色（类型 3）取并集，按角色 -> DM -> 有效熟练度
        List<Long> charIds = chars.stream().map(ScriptCharacter::getCharacterId).collect(Collectors.toList());
        Map<Long, Map<Long, Integer>> skillMap = dmSkillMatcher.loadMatrix(
                storeId, scriptId, activeDmIds, charIds);

        // 请假（半开区间精确判定）
        Set<Long> onLeaveDmIds = new HashSet<>();
        if (!activeDmIds.isEmpty()) {
            List<LeaveRecord> leaves = leaveRecordMapper.selectList(new LambdaQueryWrapper<LeaveRecord>()
                    .eq(LeaveRecord::getStoreId, storeId)
                    .eq(LeaveRecord::getStatus, LeaveStatusEnum.ACTIVE.getCode())
                    .in(LeaveRecord::getDmId, activeDmIds)
                    .le(LeaveRecord::getStartDate, endsAt.toLocalDate())
                    .ge(LeaveRecord::getEndDate, startsAt.toLocalDate()));
            for (LeaveRecord lv : leaves) {
                if (leaveOverlaps(lv, startsAt, endsAt)) {
                    onLeaveDmIds.add(lv.getDmId());
                }
            }
        }

        // 跨场主角冲突（批量一次查询）
        Set<Long> conflictDmIds = new HashSet<>();
        if (!activeDmIds.isEmpty()) {
            List<com.dmstore.dto.ConflictRow> conflicts = scheduleMapper.selectLeadConflictScheduleIds(
                    storeId, new ArrayList<>(activeDmIds), startsAt, endsAt, excludeScheduleId);
            for (com.dmstore.dto.ConflictRow row : conflicts) {
                if (row.getDmId() != null) {
                    conflictDmIds.add(row.getDmId());
                }
            }
        }

        List<CharacterAvailableDmsResponse> result = new ArrayList<>();
        for (ScriptCharacter ch : chars) {
            CharacterAvailableDmsResponse resp = new CharacterAvailableDmsResponse();
            resp.setCharacterId(ch.getCharacterId());
            resp.setCharacterName(ch.getName());
            resp.setRoleType(ch.getRoleType());
            resp.setRolePay(ch.getRolePayCents() != null ? MoneyUtil.centsToYuanStr(ch.getRolePayCents()) : null);
            resp.setNightEligible(Boolean.TRUE.equals(ch.getNightEligible()));

            if (Objects.equals(ch.getRoleType(), 1)) {
                Map<Long, Integer> charSkills = skillMap.getOrDefault(ch.getCharacterId(), Collections.emptyMap());
                if (charSkills.isEmpty()) {
                    resp.setReasonCode("NO_SKILL");
                    resp.setAvailableDms(Collections.emptyList());
                } else {
                    List<Long> sorted = charSkills.keySet().stream()
                            .filter(activeDmMap::containsKey)
                            .filter(dmId -> !onLeaveDmIds.contains(dmId) && !conflictDmIds.contains(dmId))
                            .sorted((a, b) -> {
                                int cmp = Integer.compare(
                                        charSkills.getOrDefault(b, 0), charSkills.getOrDefault(a, 0));
                                if (cmp != 0) return cmp;
                                cmp = activeDmMap.get(a).getName().compareTo(activeDmMap.get(b).getName());
                                if (cmp != 0) return cmp;
                                return Long.compare(a, b);
                            })
                            .collect(Collectors.toList());
                    List<AvailableDmResponse> candidates = new ArrayList<>();
                    for (Long dmId : sorted) {
                        AvailableDmResponse ad = new AvailableDmResponse();
                        ad.setDmId(dmId);
                        ad.setDmName(activeDmMap.get(dmId).getName());
                        ad.setProficiency(charSkills.get(dmId));
                        candidates.add(ad);
                    }
                    if (candidates.isEmpty()) {
                        resp.setReasonCode("NO_AVAILABLE_DM");
                    }
                    resp.setAvailableDms(candidates);
                }
            } else {
                List<AvailableDmResponse> candidates = activeDms.stream()
                        .filter(d -> !onLeaveDmIds.contains(d.getDmId()))
                        .sorted((a, b) -> {
                            int cmp = a.getName().compareTo(b.getName());
                            if (cmp != 0) return cmp;
                            return Long.compare(a.getDmId(), b.getDmId());
                        })
                        .map(d -> {
                            AvailableDmResponse ad = new AvailableDmResponse();
                            ad.setDmId(d.getDmId());
                            ad.setDmName(d.getName());
                            return ad;
                        })
                        .collect(Collectors.toList());
                if (candidates.isEmpty()) {
                    resp.setReasonCode("NO_AVAILABLE_DM");
                }
                resp.setAvailableDms(candidates);
            }
            result.add(resp);
        }
        return result;
    }

    // ========== 修仙预览 ==========

    @Override
    public NightSummaryResponse previewNight(NightPreviewRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        Schedule existing = null;
        if (request.getScheduleId() != null) {
            existing = scheduleMapper.selectById(request.getScheduleId());
            if (existing == null || !Objects.equals(existing.getStoreId(), storeId)) {
                throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
            }
        }
        Script script = scriptMapper.selectById(request.getScriptId());
        if (script == null || !Objects.equals(script.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        LocalDateTime startsAt = LocalDateTime.of(request.getScheduleDate(), request.getStartTime());
        LocalDateTime endsAt = LocalDateTime.of(request.getEndDate(), request.getEndTime());
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "结束时间必须晚于开始时间");
        }
        Map<Long, ScriptCharacter> charMap = loadScriptCharacters(storeId, script.getScriptId());

        boolean useExistingSnapshot = existing != null
                && Objects.equals(existing.getScriptId(), request.getScriptId())
                && Objects.equals(existing.getScheduleDate(), request.getScheduleDate())
                && StringUtils.hasText(existing.getNightRuleSnapshot());
        NightRuleSnapshot snapshot;
        if (useExistingSnapshot) {
            snapshot = calculator.deserialize(existing.getNightRuleSnapshot());
        } else {
            snapshot = resolveEffectiveSnapshot(storeId, script, request.getScheduleDate());
        }

        Set<Long> eligibleDmIds = new TreeSet<>();
        Map<Long, Boolean> existingEligible = new HashMap<>();
        if (existing != null) {
            for (ScheduleCharacterAssignment a : loadActiveAssignments(storeId, existing.getScheduleId())) {
                existingEligible.put(a.getCharacterId(), Boolean.TRUE.equals(a.getNightEligibleSnapshot()));
            }
        }
        if (request.getCharacterAssignments() != null) {
            for (CharacterAssignmentItem item : request.getCharacterAssignments()) {
                boolean eligible;
                if (useExistingSnapshot && existingEligible.containsKey(item.getCharacterId())) {
                    eligible = existingEligible.get(item.getCharacterId());
                } else {
                    ScriptCharacter sc = charMap.get(item.getCharacterId());
                    eligible = sc != null && Boolean.TRUE.equals(sc.getNightEligible());
                }
                if (eligible && item.getDmId() != null) {
                    eligibleDmIds.add(item.getDmId());
                }
            }
        }

        LocalDateTime actualEnd = request.getActualEndAt();
        if (actualEnd == null && existing != null && useExistingSnapshot) {
            actualEnd = existing.getActualEndAt();
        }
        LocalDateTime effectiveEnd = actualEnd != null ? actualEnd : endsAt;
        NightCalc night = computeNight(snapshot, effectiveEnd, eligibleDmIds);
        return buildNightSummary(night, eligibleDmIds, actualEnd != null ? "ACTUAL" : "ESTIMATED",
                actualEnd, effectiveEnd);
    }

    // ========== 实际结束时间核对 ==========

    @Override
    @Transactional
    public ScheduleResponse updateActualEnd(Long scheduleId, ActualEndRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Schedule schedule = scheduleMapper.lockById(storeId, scheduleId);
        if (schedule == null) {
            throw new BusinessException(ErrorCode.SCHEDULE_NOT_FOUND);
        }
        if (Objects.equals(schedule.getStatus(), ScheduleStatusEnum.CANCELLED.getCode())) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(), "已取消排班不可核对实际结束时间");
        }
        if (!Objects.equals(request.getRowVersion(), schedule.getRowVersion())) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "排班已被修改，请刷新后重试（当前版本：" + schedule.getRowVersion() + "）");
        }
        LocalDateTime oldActual = schedule.getActualEndAt();
        LocalDateTime newActual = request.getActualEndAt();
        if (newActual != null) {
            if (!newActual.isAfter(schedule.startsAt())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "实际结束时间必须晚于开场时间");
            }
            if (newActual.isAfter(LocalDateTime.now(clock))) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "实际结束时间不能晚于当前时间");
            }
        }
        if (Objects.equals(oldActual, newActual)) {
            return getById(scheduleId);
        }
        NightRuleSnapshot snapshot = StringUtils.hasText(schedule.getNightRuleSnapshot())
                ? calculator.deserialize(schedule.getNightRuleSnapshot()) : null;
        List<ScheduleCharacterAssignment> active = loadActiveAssignments(storeId, scheduleId);
        Set<Long> eligible = eligibleDmIds(active);

        LocalDateTime endsAt = LocalDateTime.of(schedule.getEndDate(), schedule.getEndTime());
        LocalDateTime oldEffective = oldActual != null ? oldActual : endsAt;
        LocalDateTime newEffective = newActual != null ? newActual : endsAt;
        NightCalc oldNight = computeNight(snapshot, oldEffective, eligible);
        NightCalc newNight = computeNight(snapshot, newEffective, eligible);

        Set<Long> affectedDmIds = new TreeSet<>();
        for (ScheduleCharacterAssignment a : active) {
            affectedDmIds.add(a.getDmId());
        }
        affectedDmIds.addAll(oldNight.shares.keySet());
        affectedDmIds.addAll(newNight.shares.keySet());
        String month = YearMonth.from(schedule.getScheduleDate()).toString();
        List<Payslip> affected = loadAffectedPayslips(storeId, affectedDmIds, Set.of(month));
        List<Payslip> locked = affected.stream()
                .filter(p -> !Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode()))
                .collect(Collectors.toList());
        if (!locked.isEmpty()) {
            Map<Long, String> nameMap = dmNames(locked.stream().map(Payslip::getDmId).collect(Collectors.toSet()));
            List<String> parts = new ArrayList<>();
            for (Payslip p : locked) {
                int oldShare = oldNight.shares.getOrDefault(p.getDmId(), 0);
                int newShare = newNight.shares.getOrDefault(p.getDmId(), 0);
                int delta = newShare - oldShare;
                String name = nameMap.getOrDefault(p.getDmId(), "DM" + p.getDmId());
                parts.add(name + "（应" + (delta >= 0 ? "补" : "扣")
                        + MoneyUtil.centsToYuanStr(Math.abs(delta)) + "元）");
            }
            throw new BusinessException(ErrorCode.PAYROLL_LOCKED.getCode(),
                    "受影响工资单已确认或已发放：" + String.join("、", parts) + "，请按原单号做差额调整");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        int newVersion = schedule.getRowVersion() + 1;
        int updated = scheduleMapper.update(null, new LambdaUpdateWrapper<Schedule>()
                .eq(Schedule::getScheduleId, scheduleId)
                .eq(Schedule::getStoreId, storeId)
                .eq(Schedule::getRowVersion, request.getRowVersion())
                .ne(Schedule::getStatus, ScheduleStatusEnum.CANCELLED.getCode())
                .set(Schedule::getActualEndAt, newActual)
                .set(Schedule::getIsNightShift, newNight.tier != null ? 1 : 0)
                .set(Schedule::getNightTier, newNight.tier)
                .set(Schedule::getNightPoolCents, newNight.pool)
                .set(Schedule::getNightRecipientCount, newNight.recipientCount)
                .set(Schedule::getNightExtra, newNight.distributed)
                .set(Schedule::getUpdatedAt, now)
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "排班已被修改，请刷新后重试");
        }

        ScheduleEndLog log = new ScheduleEndLog();
        log.setLogId(snowflakeIdUtil.nextId());
        log.setStoreId(storeId);
        log.setScheduleId(scheduleId);
        log.setOperatorId(securityUtil.getCurrentUserId());
        log.setOldActualEnd(oldActual);
        log.setNewActualEnd(newActual);
        log.setOldExtra(schedule.getNightExtra() != null ? schedule.getNightExtra() : 0);
        log.setNewExtra(newNight.distributed);
        log.setReason(request.getReason().trim());
        log.setCreatedAt(now);
        scheduleEndLogMapper.insert(log);

        Set<Long> draftDmIds = affected.stream()
                .filter(p -> Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode()))
                .map(Payslip::getDmId).collect(Collectors.toSet());
        if (!draftDmIds.isEmpty()) {
            payrollService.refreshDrafts(storeId, draftDmIds, Set.of(month));
        }
        return getById(scheduleId);
    }

    // ========== 校验与辅助 ==========

    private Script requireSchedulableScript(Long storeId, Long scriptId, Long scriptVersion) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null || !Objects.equals(script.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.SCRIPT_NOT_FOUND);
        }
        int curVersion = script.getRowVersion() != null ? script.getRowVersion() : 0;
        if (scriptVersion == null || !Objects.equals(scriptVersion, (long) curVersion)) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                    "剧本版本已过期，请刷新后重新确认价格（最新版本：" + script.getRowVersion() + "）");
        }
        if (!Objects.equals(script.getStatus(), ScriptStatusEnum.ACTIVE.getCode())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本已停用，不可排班");
        }
        List<ScriptCharacter> chars = scriptCharacterMapper.selectList(
                new LambdaQueryWrapper<ScriptCharacter>()
                        .eq(ScriptCharacter::getScriptId, scriptId)
                        .eq(ScriptCharacter::getStoreId, storeId));
        if (chars.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "剧本未配置角色，补齐前不可排班");
        }
        for (ScriptCharacter c : chars) {
            if (c.getRolePayCents() == null || c.getRolePayCents() < 0) {
                throw new BusinessException(ErrorCode.ROLE_PRICE_REQUIRED.getCode(),
                        "角色「" + c.getName() + "」未配置工资，请先完善剧本");
            }
        }
        return script;
    }

    private Map<Long, ScriptCharacter> loadScriptCharacters(Long storeId, Long scriptId) {
        List<ScriptCharacter> list = scriptCharacterMapper.selectList(
                new LambdaQueryWrapper<ScriptCharacter>()
                        .eq(ScriptCharacter::getScriptId, scriptId)
                        .eq(ScriptCharacter::getStoreId, storeId));
        Map<Long, ScriptCharacter> map = new LinkedHashMap<>();
        for (ScriptCharacter c : list) {
            map.put(c.getCharacterId(), c);
        }
        return map;
    }

    private NightRuleSnapshot resolveEffectiveSnapshot(Long storeId, Script script, LocalDate openDate) {
        List<NightTierRow> rows = scriptNightTierMapper.selectEffectiveTiers(storeId, script.getScriptId(), openDate);
        if (rows == null || rows.isEmpty()) {
            throw new BusinessException(ErrorCode.NIGHT_RULE_NOT_CONFIGURED);
        }
        return nightTierCalculator.buildSnapshot(rows, script.getScriptId(), script.getRowVersion().longValue(), openDate);
    }

    private Validated validateRequest(ScheduleCreateRequest request, Long storeId, Script script,
                                      Map<Long, ScriptCharacter> charMap, LocalDateTime startsAt,
                                      LocalDateTime endsAt, Long excludeScheduleId) {
        if (!endsAt.isAfter(startsAt)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "结束时间必须晚于开始时间");
        }
        if (request.getPlayerCount() == null
                || request.getPlayerCount() < script.getPlayerMin()
                || request.getPlayerCount() > script.getPlayerMax()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(),
                    "玩家人数需在 " + script.getPlayerMin() + "-" + script.getPlayerMax() + " 人之间");
        }
        List<CharacterAssignmentItem> items = request.getCharacterAssignments();
        if (items == null || items.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_ASSIGNMENT.getCode(), "角色分配不能为空");
        }
        Set<Long> seenChars = new HashSet<>();
        for (CharacterAssignmentItem item : items) {
            if (item == null || item.getCharacterId() == null || item.getDmId() == null) {
                throw new BusinessException(ErrorCode.INVALID_ASSIGNMENT.getCode(), "角色分配存在空值");
            }
            if (!seenChars.add(item.getCharacterId())) {
                throw new BusinessException(ErrorCode.INVALID_ASSIGNMENT.getCode(),
                        "同一场次不能重复分配角色：" + item.getCharacterId());
            }
            ScriptCharacter sc = charMap.get(item.getCharacterId());
            if (sc == null) {
                throw new BusinessException(ErrorCode.INVALID_ASSIGNMENT.getCode(),
                        "角色不属于当前剧本或已停用：" + item.getCharacterId());
            }
            if (sc.getRolePayCents() == null || sc.getRolePayCents() < 0) {
                throw new BusinessException(ErrorCode.ROLE_PRICE_REQUIRED.getCode(),
                        "角色「" + sc.getName() + "」未配置工资");
            }
        }
        // 必填主角必须全部有 DM
        for (ScriptCharacter sc : charMap.values()) {
            if (Objects.equals(sc.getRoleType(), 1) && !seenChars.contains(sc.getCharacterId())) {
                throw new BusinessException(ErrorCode.CHARACTER_ASSIGNMENT_REQUIRED.getCode(),
                        "主角角色「" + sc.getName() + "」必须分配DM");
            }
        }
        // DM 存在 / 本店 / 在职
        Set<Long> dmIds = items.stream().map(CharacterAssignmentItem::getDmId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, DmStaff> dmMap = new HashMap<>();
        for (DmStaff d : dmStaffMapper.selectBatchIds(dmIds)) {
            dmMap.put(d.getDmId(), d);
        }
        for (Long dmId : dmIds) {
            DmStaff dm = dmMap.get(dmId);
            if (dm == null || !Objects.equals(dm.getStoreId(), storeId)) {
                throw new BusinessException(ErrorCode.DM_NOT_FOUND.getCode(), "DM(ID=" + dmId + ")不存在");
            }
            if (!Objects.equals(dm.getStatus(), 1)) {
                throw new BusinessException(ErrorCode.DM_NOT_AVAILABLE.getCode(),
                        dm.getName() + " 非在职状态，不可排班");
            }
            validateEmployedOn(dm, request.getScheduleDate());
        }
        // 请假校验（半开区间精确判定）
        List<LeaveRecord> leaves = leaveRecordMapper.selectList(new LambdaQueryWrapper<LeaveRecord>()
                .eq(LeaveRecord::getStoreId, storeId)
                .eq(LeaveRecord::getStatus, LeaveStatusEnum.ACTIVE.getCode())
                .in(LeaveRecord::getDmId, dmIds)
                .le(LeaveRecord::getStartDate, endsAt.toLocalDate())
                .ge(LeaveRecord::getEndDate, startsAt.toLocalDate()));
        for (LeaveRecord lv : leaves) {
            if (dmIds.contains(lv.getDmId()) && leaveOverlaps(lv, startsAt, endsAt)) {
                DmStaff dm = dmMap.get(lv.getDmId());
                String name = dm != null ? dm.getName() : "DM" + lv.getDmId();
                throw new BusinessException(ErrorCode.DM_ON_LEAVE.getCode(),
                        name + " 在 " + lv.getStartDate() + " 已请假，与排班时段冲突");
            }
        }
        // 主角技能校验：与候选共用同一批量认定逻辑，逐角色检查 (characterId, dmId)
        Set<Long> leadCharIds = new HashSet<>();
        Set<Long> majorDmIds = new TreeSet<>();
        for (CharacterAssignmentItem item : items) {
            ScriptCharacter sc = charMap.get(item.getCharacterId());
            if (Objects.equals(sc.getRoleType(), 1)) {
                leadCharIds.add(item.getCharacterId());
                majorDmIds.add(item.getDmId());
            }
        }
        Map<Long, Map<Long, Integer>> skillMatrix = leadCharIds.isEmpty()
                ? Collections.emptyMap()
                : dmSkillMatcher.loadMatrix(storeId, script.getScriptId(), dmIds, leadCharIds);
        for (CharacterAssignmentItem item : items) {
            ScriptCharacter sc = charMap.get(item.getCharacterId());
            if (!Objects.equals(sc.getRoleType(), 1)) {
                continue;
            }
            Map<Long, Integer> qualified = skillMatrix.getOrDefault(item.getCharacterId(), Collections.emptyMap());
            if (!qualified.containsKey(item.getDmId())) {
                DmStaff dm = dmMap.get(item.getDmId());
                String name = dm != null ? dm.getName() : "DM" + item.getDmId();
                throw new BusinessException(ErrorCode.DM_NOT_AVAILABLE.getCode(),
                        name + " 不具备剧本《" + script.getName() + "》角色「" + sc.getName()
                                + "」的技能（需添加本剧本整本技能或该角色技能），请刷新后重试");
            }
        }
        // 跨场主角冲突（同场多角不判撞档）
        if (!majorDmIds.isEmpty()) {
            List<com.dmstore.dto.ConflictRow> conflicts = scheduleMapper.selectMajorRoleConflicts(
                    storeId, new ArrayList<>(majorDmIds), startsAt, endsAt, excludeScheduleId);
            if (!conflicts.isEmpty()) {
                com.dmstore.dto.ConflictRow row = conflicts.get(0);
                DmStaff dm = dmMap.get(row.getDmId());
                String name = dm != null ? dm.getName() : "DM" + row.getDmId();
                throw new BusinessException(ErrorCode.MAJOR_ROLE_CONFLICT.getCode(),
                        name + " 在 " + row.getStartsAt().format(DT_FMT) + "~"
                                + row.getEndsAt().format(DT_FMT) + " 已有主角排班，主角不可同时段兼任");
            }
        }
        // 房间冲突（空白房间不校验）
        String normalizedRoom = StringUtils.hasText(request.getRoomName()) ? request.getRoomName().trim() : null;
        if (normalizedRoom != null) {
            String roomKey = normalizedRoom.toLowerCase(Locale.ROOT);
            List<com.dmstore.dto.ConflictRow> roomConflicts = scheduleMapper.selectRoomConflicts(
                    storeId, roomKey, startsAt, endsAt, excludeScheduleId);
            if (!roomConflicts.isEmpty()) {
                com.dmstore.dto.ConflictRow row = roomConflicts.get(0);
                throw new BusinessException(ErrorCode.ROOM_CONFLICT.getCode(),
                        "房间「" + normalizedRoom + "」在 " + row.getStartsAt().format(DT_FMT) + "~"
                                + row.getEndsAt().format(DT_FMT) + " 已被排班占用");
            }
        }
        Validated v = new Validated();
        v.roomName = normalizedRoom;
        v.dmMap = dmMap;
        return v;
    }

    private boolean leaveOverlaps(LeaveRecord lv, LocalDateTime startsAt, LocalDateTime endsAt) {
        return LeaveTimeSupport.of(lv).overlaps(startsAt, endsAt);
    }

    /** 本店在职员工列表中符合在职日期边界的员工（所有角色适用，按开场日期判定） */
    private List<DmStaff> loadEmployedDms(Long storeId, LocalDate scheduleDate) {
        List<DmStaff> active = dmStaffMapper.selectList(new LambdaQueryWrapper<DmStaff>()
                .eq(DmStaff::getStoreId, storeId)
                .eq(DmStaff::getStatus, 1)
                .orderByAsc(DmStaff::getName)
                .orderByAsc(DmStaff::getDmId));
        if (active == null) {
            return Collections.emptyList();
        }
        return active.stream().filter(d -> isEmployedOn(d, scheduleDate)).collect(Collectors.toList());
    }

    /** 入职日不晚于开场日、离职日为空或不早于开场日；入职日为空不得扩大范围 */
    private boolean isEmployedOn(DmStaff dm, LocalDate scheduleDate) {
        if (dm == null || scheduleDate == null || dm.getJoinedAt() == null) {
            return false;
        }
        if (dm.getJoinedAt().isAfter(scheduleDate)) {
            return false;
        }
        return dm.getLeftAt() == null || !dm.getLeftAt().isBefore(scheduleDate);
    }

    private void validateEmployedOn(DmStaff dm, LocalDate scheduleDate) {
        if (dm.getJoinedAt() == null) {
            throw new BusinessException(ErrorCode.DM_NOT_AVAILABLE.getCode(),
                    dm.getName() + " 入职日期为空，请先核对员工资料后再排班");
        }
        if (dm.getJoinedAt().isAfter(scheduleDate)) {
            throw new BusinessException(ErrorCode.DM_NOT_AVAILABLE.getCode(),
                    dm.getName() + " 在 " + scheduleDate + " 尚未入职，不可排班");
        }
        if (dm.getLeftAt() != null && dm.getLeftAt().isBefore(scheduleDate)) {
            throw new BusinessException(ErrorCode.DM_NOT_AVAILABLE.getCode(),
                    dm.getName() + " 在 " + scheduleDate + " 已离职，不可排班");
        }
    }

    private ScheduleCharacterAssignment buildAssignmentFromCharacter(Long storeId, Long scheduleId,
                                                                     Long scriptId, ScriptCharacter sc,
                                                                     Long dmId, LocalDateTime now) {
        ScheduleCharacterAssignment a = new ScheduleCharacterAssignment();
        a.setStoreId(storeId);
        a.setScheduleId(scheduleId);
        a.setScriptId(scriptId);
        a.setCharacterId(sc.getCharacterId());
        a.setDmId(dmId);
        a.setCharacterNameSnapshot(sc.getName());
        a.setRoleTypeSnapshot(sc.getRoleType());
        a.setPayCentsSnapshot(sc.getRolePayCents());
        a.setNightEligibleSnapshot(Boolean.TRUE.equals(sc.getNightEligible()));
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        return a;
    }

    private Set<Long> eligibleDmIds(Collection<ScheduleCharacterAssignment> assignments) {
        Set<Long> ids = new TreeSet<>();
        for (ScheduleCharacterAssignment a : assignments) {
            if (Boolean.TRUE.equals(a.getNightEligibleSnapshot()) && a.getDmId() != null) {
                ids.add(a.getDmId());
            }
        }
        return ids;
    }

    private NightCalc computeNight(NightRuleSnapshot snapshot, LocalDateTime effectiveEnd,
                                   Set<Long> eligibleDmIds) {
        NightCalc calc = new NightCalc();
        if (snapshot == null || effectiveEnd == null) {
            calc.shares = Collections.emptyMap();
            return calc;
        }
        calc.tier = nightTierCalculator.matchTier(snapshot, effectiveEnd);
        calc.pool = calc.tier != null ? nightTierCalculator.effectiveCents(snapshot, calc.tier) : 0;
        Set<Long> eligible = calc.tier != null ? eligibleDmIds : Collections.emptySet();
        calc.recipientCount = calc.tier != null ? eligible.size() : 0;
        calc.shares = calculator.distribute(calc.pool, eligible);
        calc.distributed = calc.shares.values().stream().mapToInt(Integer::intValue).sum();
        return calc;
    }

    private List<ScheduleCharacterAssignment> loadActiveAssignments(Long storeId, Long scheduleId) {
        return assignmentMapper.selectList(new LambdaQueryWrapper<ScheduleCharacterAssignment>()
                .eq(ScheduleCharacterAssignment::getStoreId, storeId)
                .eq(ScheduleCharacterAssignment::getScheduleId, scheduleId)
                .orderByAsc(ScheduleCharacterAssignment::getRoleTypeSnapshot)
                .orderByAsc(ScheduleCharacterAssignment::getAssignmentId));
    }

    private List<Payslip> loadAffectedPayslips(Long storeId, Collection<Long> dmIds, Collection<String> months) {
        if (dmIds == null || dmIds.isEmpty() || months == null || months.isEmpty()) {
            return Collections.emptyList();
        }
        return payslipMapper.selectList(new LambdaQueryWrapper<Payslip>()
                .eq(Payslip::getStoreId, storeId)
                .in(Payslip::getDmId, dmIds)
                .in(Payslip::getYearMonth, months));
    }

    private void rejectIfLocked(Long storeId, List<Payslip> payslips, String action) {
        List<Payslip> locked = payslips.stream()
                .filter(p -> !Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode()))
                .collect(Collectors.toList());
        if (locked.isEmpty()) {
            return;
        }
        Map<Long, String> names = dmNames(locked.stream().map(Payslip::getDmId).collect(Collectors.toSet()));
        String detail = locked.stream()
                .map(p -> names.getOrDefault(p.getDmId(), "DM" + p.getDmId()) + "(" + p.getYearMonth() + ")")
                .distinct().collect(Collectors.joining("、"));
        throw new BusinessException(ErrorCode.PAYROLL_LOCKED.getCode(),
                "无法" + action + "：受影响工资单已确认或已发放：" + detail + "，请走差额调整");
    }

    private void refreshDraftPayslips(Long storeId, List<Payslip> affected) {
        Map<String, Set<Long>> byMonth = new TreeMap<>();
        for (Payslip p : affected) {
            if (Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
                byMonth.computeIfAbsent(p.getYearMonth(), k -> new TreeSet<>()).add(p.getDmId());
            }
        }
        for (Map.Entry<String, Set<Long>> entry : byMonth.entrySet()) {
            payrollService.refreshDrafts(storeId, entry.getValue(), Set.of(entry.getKey()));
        }
    }

    private void ensureNoActiveSeatLocks(Long scheduleId) {
        long count = seatLockRecordMapper.countActiveBySchedule(scheduleId);
        if (count > 0) {
            throw new BusinessException(ErrorCode.CONFLICT.getCode(),
                    "该排班仍有关联席次锁定(" + count + "条)，请先解除后再操作");
        }
    }

    private Map<Long, String> dmNames(Set<Long> dmIds) {
        Map<Long, String> map = new HashMap<>();
        if (dmIds == null || dmIds.isEmpty()) {
            return map;
        }
        for (DmStaff d : dmStaffMapper.selectBatchIds(dmIds)) {
            map.put(d.getDmId(), d.getName());
        }
        return map;
    }

    // ========== 响应映射 ==========

    private List<ScheduleResponse> toResponses(List<Schedule> schedules) {
        if (schedules == null || schedules.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> scheduleIds = schedules.stream().map(Schedule::getScheduleId).collect(Collectors.toList());
        List<ScheduleCharacterAssignment> assignments = assignmentMapper.selectList(
                new LambdaQueryWrapper<ScheduleCharacterAssignment>()
                        .in(ScheduleCharacterAssignment::getScheduleId, scheduleIds)
                        .orderByAsc(ScheduleCharacterAssignment::getRoleTypeSnapshot)
                        .orderByAsc(ScheduleCharacterAssignment::getAssignmentId));
        Map<Long, List<ScheduleCharacterAssignment>> bySchedule = assignments.stream()
                .collect(Collectors.groupingBy(ScheduleCharacterAssignment::getScheduleId));
        Set<Long> dmIds = assignments.stream().map(ScheduleCharacterAssignment::getDmId)
                .collect(Collectors.toSet());
        Map<Long, String> dmNameMap = dmNames(dmIds);
        List<ScheduleResponse> result = new ArrayList<>();
        for (Schedule s : schedules) {
            result.add(buildResponse(s, bySchedule.getOrDefault(s.getScheduleId(), Collections.emptyList()), dmNameMap));
        }
        return result;
    }

    private ScheduleResponse buildResponse(Schedule s, List<ScheduleCharacterAssignment> assignments,
                                           Map<Long, String> dmNameMap) {
        ScheduleResponse rsp = new ScheduleResponse();
        rsp.setScheduleId(s.getScheduleId());
        rsp.setStoreId(s.getStoreId());
        rsp.setScriptId(s.getScriptId());
        rsp.setScriptName(s.getScriptNameSnapshot());
        rsp.setScriptNameSnapshot(s.getScriptNameSnapshot());
        rsp.setScheduleDate(s.getScheduleDate());
        rsp.setStartTime(s.getStartTime());
        rsp.setEndDate(s.getEndDate());
        rsp.setEndTime(s.getEndTime());
        rsp.setActualEndAt(s.getActualEndAt());
        rsp.setPlayerCount(s.getPlayerCount());
        rsp.setRoomName(s.getRoomName());
        rsp.setIsNightShift(s.getIsNightShift());
        rsp.setNightTier(s.getNightTier());
        rsp.setNightExtra(MoneyUtil.centsToYuanStr(s.getNightExtra() != null ? s.getNightExtra() : 0));
        rsp.setStatus(s.getStatus());
        rsp.setStatusName(statusName(s.getStatus()));
        rsp.setRemark(s.getRemark());
        rsp.setRowVersion(s.getRowVersion());
        rsp.setCreatedBy(s.getCreatedBy());
        rsp.setCreatedAt(s.getCreatedAt());
        rsp.setUpdatedAt(s.getUpdatedAt());

        List<ScheduleResponse.CharacterAssignmentDetail> details = new ArrayList<>();
        for (ScheduleCharacterAssignment a : assignments) {
            ScheduleResponse.CharacterAssignmentDetail d = new ScheduleResponse.CharacterAssignmentDetail();
            d.setAssignmentId(a.getAssignmentId());
            d.setCharacterId(a.getCharacterId());
            d.setCharacterName(a.getCharacterNameSnapshot());
            d.setRoleType(a.getRoleTypeSnapshot());
            d.setDmId(a.getDmId());
            d.setDmName(dmNameMap.getOrDefault(a.getDmId(), ""));
            d.setNightEligible(Boolean.TRUE.equals(a.getNightEligibleSnapshot()));
            details.add(d);
        }
        rsp.setCharacterAssignments(details);

        Set<Long> eligible = new TreeSet<>();
        for (ScheduleCharacterAssignment a : assignments) {
            if (Boolean.TRUE.equals(a.getNightEligibleSnapshot()) && a.getDmId() != null) {
                eligible.add(a.getDmId());
            }
        }
        NightCalc night = new NightCalc();
        night.tier = s.getNightTier();
        night.pool = s.getNightPoolCents() != null ? s.getNightPoolCents() : 0;
        night.recipientCount = s.getNightRecipientCount() != null ? s.getNightRecipientCount() : 0;
        night.shares = night.tier != null ? calculator.distribute(night.pool, eligible) : Collections.emptyMap();
        night.distributed = s.getNightExtra() != null ? s.getNightExtra() : 0;
        LocalDateTime endsAt = LocalDateTime.of(s.getEndDate(), s.getEndTime());
        LocalDateTime actual = s.getActualEndAt();
        LocalDateTime effectiveEnd = actual != null ? actual : endsAt;
        rsp.setNightSummary(buildNightSummary(night, eligible,
                actual != null ? "ACTUAL" : "ESTIMATED", actual, effectiveEnd));
        return rsp;
    }

    private NightSummaryResponse buildNightSummary(NightCalc night, Set<Long> eligibleDmIds,
                                                    String timeSource, LocalDateTime actualEndAt,
                                                    LocalDateTime effectiveEndAt) {
        NightSummaryResponse r = new NightSummaryResponse();
        r.setTimeSource(timeSource);
        r.setActualEndAt(actualEndAt);
        r.setEffectiveEndAt(effectiveEndAt);
        r.setTier(night.tier);
        r.setPoolAmount(MoneyUtil.centsToYuanStr(night.pool));
        r.setRecipientCount(night.recipientCount);
        r.setDistributedAmount(MoneyUtil.centsToYuanStr(night.distributed));
        Map<Long, String> nameMap = dmNames(new HashSet<>(night.shares.keySet()));
        List<NightSummaryResponse.NightShare> shares = new ArrayList<>();
        for (Map.Entry<Long, Integer> e : night.shares.entrySet()) {
            NightSummaryResponse.NightShare sh = new NightSummaryResponse.NightShare();
            sh.setDmId(e.getKey());
            sh.setDmName(nameMap.getOrDefault(e.getKey(), ""));
            sh.setAmount(MoneyUtil.centsToYuanStr(e.getValue()));
            shares.add(sh);
        }
        r.setShares(shares);
        List<String> hints = new ArrayList<>();
        if (night.tier == null) {
            hints.add("时段外");
        } else if (night.pool == 0) {
            hints.add("该档为零");
        } else if (eligibleDmIds == null || eligibleDmIds.isEmpty()) {
            hints.add("无符合补贴条件的已分配 DM");
        }
        r.setHints(hints);
        return r;
    }

    private static String statusName(Integer status) {
        if (status == null) return null;
        for (ScheduleStatusEnum e : ScheduleStatusEnum.values()) {
            if (e.getCode() == status) return e.getName();
        }
        return null;
    }

    private static class Validated {
        String roomName;
        Map<Long, DmStaff> dmMap;
    }

    private static class NightCalc {
        Integer tier;
        int pool;
        int recipientCount;
        int distributed;
        Map<Long, Integer> shares = Collections.emptyMap();
    }
}
