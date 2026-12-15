package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.AdjustmentRequest;
import com.dmstore.dto.request.PayrollGenerateRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.PayslipDetailResponse;
import com.dmstore.dto.response.PayslipResponse;
import com.dmstore.dto.StoreMonthRow;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.Payslip;
import com.dmstore.entity.PayslipAdjustment;
import com.dmstore.entity.PayslipDetail;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.ScheduleCharacterAssignment;
import com.dmstore.entity.TieredBasePayConfig;
import com.dmstore.enums.PayslipStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.PayslipAdjustmentMapper;
import com.dmstore.mapper.PayslipDetailMapper;
import com.dmstore.mapper.PayslipMapper;
import com.dmstore.mapper.ScheduleCharacterAssignmentMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.mapper.TieredBasePayConfigMapper;
import com.dmstore.service.PayrollService;
import com.dmstore.service.support.NightAllowanceCalculator;
import com.dmstore.util.DateUtil;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PayrollServiceImpl implements PayrollService {

    private static final int DETAIL_TYPE_BASE = 1;
    private static final int DETAIL_TYPE_NIGHT = 5;
    private static final int DETAIL_TYPE_SENIORITY = 6;
    private static final int DETAIL_TYPE_ROLE = 8;

    private final PayslipMapper payslipMapper;
    private final PayslipDetailMapper payslipDetailMapper;
    private final PayslipAdjustmentMapper payslipAdjustmentMapper;
    private final DmStaffMapper dmStaffMapper;
    private final ScheduleMapper scheduleMapper;
    private final ScheduleCharacterAssignmentMapper assignmentMapper;
    private final TieredBasePayConfigMapper tieredBasePayConfigMapper;
    private final StoreMapper storeMapper;
    private final NightAllowanceCalculator calculator;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;
    private final Clock clock;
    private final PlatformTransactionManager transactionManager;

    // ========== 生成 ==========

    @Override
    @Transactional
    public List<PayslipResponse> generate(PayrollGenerateRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        String yearMonth = request.getYearMonth();
        YearMonth ym = YearMonth.parse(yearMonth);
        LocalDate monthStart = ym.atDay(1);
        LocalDate nextMonthStart = ym.plusMonths(1).atDay(1);
        LocalDateTime asOf = LocalDateTime.now(clock);
        LocalDateTime now = asOf;

        storeMapper.lockStore(storeId);

        MonthContext ctx = loadMonthContext(storeId, monthStart, nextMonthStart, yearMonth, asOf);
        List<TieredBasePayConfig> tierConfigs = loadTierConfigs(storeId);

        // DM 集合：原在职集合与到期分配涉及人员的并集
        List<DmStaff> activeDms = dmStaffMapper.selectList(new LambdaQueryWrapper<DmStaff>()
                .eq(DmStaff::getStoreId, storeId)
                .eq(DmStaff::getStatus, 1));
        Set<Long> allDmIds = new HashSet<>();
        for (DmStaff d : activeDms) {
            allDmIds.add(d.getDmId());
        }
        for (List<ScheduleCharacterAssignment> list : ctx.assignmentsBySchedule.values()) {
            for (ScheduleCharacterAssignment a : list) {
                allDmIds.add(a.getDmId());
            }
        }
        Map<Long, DmStaff> dmMap = new HashMap<>();
        if (!allDmIds.isEmpty()) {
            for (DmStaff d : dmStaffMapper.selectBatchIds(allDmIds)) {
                if (!Objects.equals(d.getStoreId(), storeId)) {
                    throw incomplete("DM(ID=" + d.getDmId() + ") 不属于当前门店");
                }
                dmMap.put(d.getDmId(), d);
            }
        }
        for (Long id : allDmIds) {
            if (!dmMap.containsKey(id)) {
                throw incomplete("缺失员工档案 DM(ID=" + id + ")");
            }
        }

        Set<Long> targetIds = new TreeSet<>();
        if (request.getDmId() != null) {
            DmStaff single = dmMap.get(request.getDmId());
            if (single == null) {
                single = dmStaffMapper.selectById(request.getDmId());
                if (single == null || !Objects.equals(single.getStoreId(), storeId)) {
                    throw new BusinessException(ErrorCode.DM_NOT_FOUND);
                }
                dmMap.put(single.getDmId(), single);
            }
            targetIds.add(request.getDmId());
        } else {
            for (DmStaff d : activeDms) {
                targetIds.add(d.getDmId());
            }
            targetIds.addAll(allDmIds);
        }
        if (targetIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<Payslip> allRows = payslipMapper.selectAllByStoreMonth(storeId, yearMonth);
        Map<Long, Payslip> existingByDm = new HashMap<>();
        for (Payslip p : allRows) {
            if (p.getDeleted() != null && p.getDeleted() != 0) {
                if (targetIds.contains(p.getDmId())) {
                    throw incomplete("DM(ID=" + p.getDmId() + ") 在 " + yearMonth + " 存在已删除工资单，无法新建");
                }
                continue;
            }
            existingByDm.put(p.getDmId(), p);
        }

        Map<Long, Long> adjustmentSums = loadAdjustmentSums(existingByDm.values().stream()
                .filter(p -> Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode()))
                .map(Payslip::getPayslipId).collect(Collectors.toList()));
        Map<Long, List<PayslipDetail>> existingDetails = loadActiveDetails(
                existingByDm.values().stream()
                        .filter(p -> Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode()))
                        .map(Payslip::getPayslipId).collect(Collectors.toList()));

        boolean singleMode = request.getDmId() != null;
        List<PayslipResponse> results = new ArrayList<>();
        for (Long dmId : targetIds) {
            DmStaff dm = dmMap.get(dmId);
            Payslip existing = existingByDm.get(dmId);
            if (existing != null && !Objects.equals(existing.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
                if (singleMode) {
                    throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED.getCode(),
                            dm.getName() + " 的工资单非草稿状态，无法重算");
                }
                continue;
            }
            long adjCents = existing != null ? adjustmentSums.getOrDefault(existing.getPayslipId(), 0L) : 0L;
            Computed computed = computeForDm(dm, ctx, tierConfigs, yearMonth, adjCents);
            if (existing != null && !singleMode
                    && isUnchanged(existing, computed, existingDetails.get(existing.getPayslipId()))) {
                continue;
            }
            Payslip saved = writeComputed(existing, dmId, storeId, yearMonth, computed, asOf, now);
            results.add(toResponse(saved, dm.getName()));
        }
        return results;
    }

    @Override
    public PageResult<PayslipResponse> list(String yearMonth, Integer page, Integer size) {
        Long storeId = securityUtil.getCurrentStoreId();
        LambdaQueryWrapper<Payslip> wrapper = new LambdaQueryWrapper<Payslip>()
                .eq(Payslip::getStoreId, storeId)
                .eq(StringUtils.hasText(yearMonth), Payslip::getYearMonth, yearMonth)
                .orderByDesc(Payslip::getCreatedAt);

        Page<Payslip> mpPage = new Page<>(page != null ? page : 1, size != null ? size : 20);
        Page<Payslip> result = payslipMapper.selectPage(mpPage, wrapper);

        if (result.getRecords().isEmpty()) {
            return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), Collections.emptyList());
        }
        Set<Long> dmIds = result.getRecords().stream().map(Payslip::getDmId).collect(Collectors.toSet());
        Map<Long, String> dmNameMap = dmStaffMapper.selectBatchIds(dmIds).stream()
                .collect(Collectors.toMap(DmStaff::getDmId, DmStaff::getName));
        List<PayslipResponse> records = result.getRecords().stream()
                .map(p -> toResponse(p, dmNameMap.getOrDefault(p.getDmId(), "")))
                .collect(Collectors.toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    @Transactional
    public PayslipDetailResponse getDetail(Long payslipId) {
        Long storeId = securityUtil.getCurrentStoreId();
        Payslip payslip = payslipMapper.selectById(payslipId);
        if (payslip == null || !Objects.equals(payslip.getStoreId(), storeId)) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        // 进入草稿预览前再次核对是否有新到期场次
        if (Objects.equals(payslip.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
            storeMapper.lockStore(storeId);
            boolean updated = refreshOneIfDue(storeId, payslip.getDmId(), payslip.getYearMonth(),
                    LocalDateTime.now(clock));
            if (updated) {
                payslip = payslipMapper.selectById(payslipId);
            }
        }
        DmStaff dm = dmStaffMapper.selectById(payslip.getDmId());
        String dmName = dm != null ? dm.getName() : "";
        Integer employmentType = dm != null ? dm.getEmploymentType() : null;

        List<PayslipDetail> details = payslipDetailMapper.selectList(
                new LambdaQueryWrapper<PayslipDetail>().eq(PayslipDetail::getPayslipId, payslipId)
                        .orderByAsc(PayslipDetail::getStartsAtSnapshot).orderByAsc(PayslipDetail::getDetailId));
        List<PayslipAdjustment> adjustments = payslipAdjustmentMapper.selectList(
                new LambdaQueryWrapper<PayslipAdjustment>().eq(PayslipAdjustment::getPayslipId, payslipId)
                        .orderByAsc(PayslipAdjustment::getCreatedAt));
        return toDetailResponse(payslip, dmName, employmentType, details, adjustments);
    }

    // ========== 确认 / 发放 ==========

    @Override
    public void confirm(List<Long> payslipIds, Map<Long, Integer> versions) {
        Long storeId = securityUtil.getCurrentStoreId();
        if (payslipIds == null || payslipIds.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "工资单ID列表不能为空");
        }
        List<Long> uniqueIds = payslipIds.stream().distinct().sorted().collect(Collectors.toList());
        if (uniqueIds.size() != payslipIds.size()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "工资单ID列表存在重复");
        }
        if (versions == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "缺少工资单版本信息");
        }
        for (Long id : uniqueIds) {
            if (versions.get(id) == null) {
                throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "缺少工资单版本：" + id);
            }
        }

        // 第一步：独立事务检测是否存在新到期场次并刷新草稿
        TransactionTemplate newTx = new TransactionTemplate(transactionManager);
        newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        Boolean changed = newTx.execute(status -> {
            storeMapper.lockStore(storeId);
            LocalDateTime asOf = LocalDateTime.now(clock);
            List<Payslip> slips = new ArrayList<>();
            for (Long id : uniqueIds) {
                Payslip p = payslipMapper.selectById(id);
                if (p == null || !Objects.equals(p.getStoreId(), storeId)) {
                    throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
                }
                if (Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
                    slips.add(p);
                }
            }
            boolean any = false;
            for (Payslip p : slips) {
                boolean updated = refreshOneIfDue(storeId, p.getDmId(), p.getYearMonth(), asOf);
                any = any || updated;
            }
            return any;
        });
        if (Boolean.TRUE.equals(changed)) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "金额已变化，请重新核对");
        }

        // 第二步：事务内锁定并批量确认
        TransactionTemplate requiredTx = new TransactionTemplate(transactionManager);
        requiredTx.executeWithoutResult(status -> doConfirm(storeId, uniqueIds, versions));
    }

    private void doConfirm(Long storeId, List<Long> idsSorted, Map<Long, Integer> versions) {
        storeMapper.lockStore(storeId);
        LocalDateTime now = LocalDateTime.now(clock);
        Long operator = securityUtil.getCurrentUserId();
        for (Long id : idsSorted) {
            Payslip p = payslipMapper.lockById(storeId, id);
            if (p == null) {
                throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND.getCode(), "工资单不存在：" + id);
            }
            if (!Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
                throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED.getCode(),
                        "工资单（ID=" + id + "）非草稿状态，无法确认");
            }
            Integer expectedVersion = versions.get(id);
            if (!Objects.equals(p.getRowVersion(), expectedVersion)) {
                throw new BusinessException(ErrorCode.STALE_VERSION.getCode(),
                        "工资单（ID=" + id + "）版本已变化，请刷新后重试");
            }
            validatePayslipInvariants(p);

            // 仍存在未取消且预计尚未结束的分配时拒绝确认
            YearMonth ym = YearMonth.parse(p.getYearMonth());
            LocalDate monthStart = ym.atDay(1);
            LocalDate nextMonthStart = ym.plusMonths(1).atDay(1);
            int pending = scheduleMapper.countUnfinishedAssignmentsForDm(
                    storeId, p.getDmId(), monthStart, nextMonthStart, now);
            if (pending > 0) {
                DmStaff dm = dmStaffMapper.selectById(p.getDmId());
                String name = dm != null ? dm.getName() : "DM" + p.getDmId();
                throw new BusinessException(ErrorCode.CONFLICT.getCode(),
                        name + " 在 " + p.getYearMonth() + " 仍有 " + pending + " 场未到期排班，请等待到期并刷新后再确认");
            }
            int updated = payslipMapper.update(null, new LambdaUpdateWrapper<Payslip>()
                    .eq(Payslip::getPayslipId, id)
                    .eq(Payslip::getStoreId, storeId)
                    .eq(Payslip::getStatus, PayslipStatusEnum.DRAFT.getCode())
                    .eq(Payslip::getRowVersion, expectedVersion)
                    .set(Payslip::getStatus, PayslipStatusEnum.CONFIRMED.getCode())
                    .set(Payslip::getConfirmedBy, operator)
                    .set(Payslip::getConfirmedAt, now)
                    .set(Payslip::getUpdatedAt, now)
                    .setSql("row_version = row_version + 1"));
            if (updated != 1) {
                throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "工资单状态已变化，请刷新后重试");
            }
        }
    }

    @Override
    @Transactional
    public void markPaid(Long payslipId) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Payslip p = payslipMapper.lockById(storeId, payslipId);
        if (p == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        if (Objects.equals(p.getStatus(), PayslipStatusEnum.PAID.getCode())) {
            return; // 幂等，不重复记账
        }
        if (!Objects.equals(p.getStatus(), PayslipStatusEnum.CONFIRMED.getCode())) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED.getCode(), "工资单尚未确认，不能发放");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = payslipMapper.update(null, new LambdaUpdateWrapper<Payslip>()
                .eq(Payslip::getPayslipId, payslipId)
                .eq(Payslip::getStoreId, storeId)
                .eq(Payslip::getStatus, PayslipStatusEnum.CONFIRMED.getCode())
                .set(Payslip::getStatus, PayslipStatusEnum.PAID.getCode())
                .set(Payslip::getPaidAt, now)
                .set(Payslip::getUpdatedAt, now)
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
        }
    }

    // ========== 手调 ==========

    @Override
    @Transactional
    public void addAdjustment(Long payslipId, AdjustmentRequest request) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Payslip p = payslipMapper.lockById(storeId, payslipId);
        if (p == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        if (!Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
        }
        int amountCents = toSignedCents(request.getAmount());
        if (amountCents == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "调整金额不能为 0");
        }
        if (!StringUtils.hasText(request.getReason())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "调整原因不能为空");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        PayslipAdjustment adj = new PayslipAdjustment();
        adj.setAdjustmentId(snowflakeIdUtil.nextId());
        adj.setPayslipId(payslipId);
        adj.setAmount(amountCents);
        adj.setReason(request.getReason().trim());
        adj.setApprovedBy(securityUtil.getCurrentUserId());
        adj.setCreatedAt(now);
        adj.setUpdatedAt(now);
        payslipAdjustmentMapper.insert(adj);

        long adjSum = payslipAdjustmentMapper.sumActiveByPayslip(payslipId);
        updateAdjustmentTotals(p, adjSum, now);
    }

    @Override
    @Transactional
    public void removeAdjustment(Long payslipId, Long adjustmentId) {
        Long storeId = securityUtil.getCurrentStoreId();
        storeMapper.lockStore(storeId);
        Payslip p = payslipMapper.lockById(storeId, payslipId);
        if (p == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        if (!Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
        }
        PayslipAdjustment adj = payslipAdjustmentMapper.selectById(adjustmentId);
        if (adj == null || !Objects.equals(adj.getPayslipId(), payslipId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        payslipAdjustmentMapper.deleteById(adjustmentId);
        long adjSum = payslipAdjustmentMapper.sumActiveByPayslip(payslipId);
        updateAdjustmentTotals(p, adjSum, LocalDateTime.now(clock));
    }

    private void updateAdjustmentTotals(Payslip p, long adjSum, LocalDateTime now) {
        long base = nvl(p.getTotalBasePay());
        long role = nvl(p.getTotalRolePay());
        long night = nvl(p.getTotalNightExtra());
        long seniority = nvl(p.getTotalSeniorityBonus());
        long total = base + role + night + seniority + adjSum;
        int expectedVersion = p.getRowVersion() != null ? p.getRowVersion() : 0;
        int updated = payslipMapper.update(null, new LambdaUpdateWrapper<Payslip>()
                .eq(Payslip::getPayslipId, p.getPayslipId())
                .eq(Payslip::getStoreId, p.getStoreId())
                .eq(Payslip::getStatus, PayslipStatusEnum.DRAFT.getCode())
                .eq(Payslip::getRowVersion, expectedVersion)
                .set(Payslip::getTotalAdjustment, adjSum)
                .set(Payslip::getTotalAmount, total)
                .set(Payslip::getUpdatedAt, now)
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "工资单已变化，请刷新后重试");
        }
    }

    private static int toSignedCents(BigDecimal yuan) {
        if (yuan == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), "调整金额不能为空");
        }
        try {
            BigDecimal stripped = yuan.stripTrailingZeros();
            if (stripped.scale() > 2) {
                throw new IllegalArgumentException("金额最多保留两位小数");
            }
            if (stripped.abs().compareTo(MoneyUtil.MAX_YUAN) > 0) {
                throw new IllegalArgumentException("金额超出范围");
            }
            return stripped.movePointRight(2).intValueExact();
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.getCode(), e.getMessage());
        }
    }

    // ========== 草稿刷新 ==========

    @Override
    @Transactional
    public void refreshDrafts(Long storeId, Collection<Long> dmIds, Collection<String> yearMonths) {
        if (dmIds == null || dmIds.isEmpty() || yearMonths == null || yearMonths.isEmpty()) {
            return;
        }
        LocalDateTime asOf = LocalDateTime.now(clock);
        refreshDraftsInternal(storeId, new TreeSet<>(dmIds), new TreeSet<>(yearMonths), asOf, true);
    }

    private boolean refreshDraftsInternal(Long storeId, Collection<Long> dmIds,
                                          Collection<String> yearMonths, LocalDateTime asOf, boolean onlyIfChanged) {
        boolean anyUpdated = false;
        List<TieredBasePayConfig> tierConfigs = loadTierConfigs(storeId);
        for (String yearMonth : yearMonths) {
            YearMonth ym = YearMonth.parse(yearMonth);
            LocalDate monthStart = ym.atDay(1);
            LocalDate nextMonthStart = ym.plusMonths(1).atDay(1);
            MonthContext ctx = loadMonthContext(storeId, monthStart, nextMonthStart, yearMonth, asOf);
            for (Long dmId : dmIds) {
                Payslip p = payslipMapper.lockByDmMonth(storeId, dmId, yearMonth);
                if (p == null) {
                    continue;
                }
                if (!Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
                    throw new BusinessException(ErrorCode.PAYROLL_LOCKED.getCode(),
                            "DM(ID=" + dmId + ") 在 " + yearMonth + " 的工资单已确认或已发放");
                }
                DmStaff dm = dmStaffMapper.selectById(dmId);
                if (dm == null || !Objects.equals(dm.getStoreId(), storeId)) {
                    throw incomplete("缺失员工档案 DM(ID=" + dmId + ")");
                }
                long adjSum = payslipAdjustmentMapper.sumActiveByPayslip(p.getPayslipId());
                Computed computed = computeForDm(dm, ctx, tierConfigs, yearMonth, adjSum);
                List<PayslipDetail> oldDetails = payslipDetailMapper.selectList(
                        new LambdaQueryWrapper<PayslipDetail>().eq(PayslipDetail::getPayslipId, p.getPayslipId())
                                .in(PayslipDetail::getDetailType, DETAIL_TYPE_BASE, DETAIL_TYPE_NIGHT,
                                        DETAIL_TYPE_SENIORITY, DETAIL_TYPE_ROLE));
                if (onlyIfChanged && isUnchanged(p, computed, oldDetails)) {
                    continue;
                }
                LocalDateTime now = LocalDateTime.now(clock);
                writeComputed(p, dmId, storeId, yearMonth, computed, asOf, now);
                anyUpdated = true;
            }
        }
        return anyUpdated;
    }

    private boolean refreshOneIfDue(Long storeId, Long dmId, String yearMonth, LocalDateTime asOf) {
        YearMonth ym = YearMonth.parse(yearMonth);
        LocalDate monthStart = ym.atDay(1);
        LocalDate nextMonthStart = ym.plusMonths(1).atDay(1);
        Payslip p = payslipMapper.lockByDmMonth(storeId, dmId, yearMonth);
        if (p == null || !Objects.equals(p.getStatus(), PayslipStatusEnum.DRAFT.getCode())) {
            return false;
        }
        List<TieredBasePayConfig> tierConfigs = loadTierConfigs(storeId);
        MonthContext ctx = loadMonthContext(storeId, monthStart, nextMonthStart, yearMonth, asOf);
        DmStaff dm = dmStaffMapper.selectById(dmId);
        if (dm == null || !Objects.equals(dm.getStoreId(), storeId)) {
            throw incomplete("缺失员工档案 DM(ID=" + dmId + ")");
        }
        long adjSum = payslipAdjustmentMapper.sumActiveByPayslip(p.getPayslipId());
        Computed computed = computeForDm(dm, ctx, tierConfigs, yearMonth, adjSum);
        List<PayslipDetail> oldDetails = payslipDetailMapper.selectList(
                new LambdaQueryWrapper<PayslipDetail>().eq(PayslipDetail::getPayslipId, p.getPayslipId())
                        .in(PayslipDetail::getDetailType, DETAIL_TYPE_BASE, DETAIL_TYPE_NIGHT,
                                DETAIL_TYPE_SENIORITY, DETAIL_TYPE_ROLE));
        if (isUnchanged(p, computed, oldDetails)) {
            return false;
        }
        writeComputed(p, dmId, storeId, yearMonth, computed, asOf, LocalDateTime.now(clock));
        return true;
    }

    @Override
    public void refreshDueDrafts() {
        List<StoreMonthRow> rows;
        try {
            rows = payslipMapper.selectDraftStoreMonths();
        } catch (Exception e) {
            log.warn("到期草稿扫描查询失败", e);
            return;
        }
        if (rows == null || rows.isEmpty()) {
            return;
        }
        Map<Long, List<String>> byStore = new LinkedHashMap<>();
        for (StoreMonthRow r : rows) {
            byStore.computeIfAbsent(r.getStoreId(), k -> new ArrayList<>()).add(r.getYearMonth());
        }
        for (Map.Entry<Long, List<String>> entry : byStore.entrySet()) {
            Long storeId = entry.getKey();
            TransactionTemplate tx = new TransactionTemplate(transactionManager);
            tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            try {
                tx.executeWithoutResult(status -> {
                    storeMapper.lockStore(storeId);
                    LocalDateTime asOf = LocalDateTime.now(clock);
                    for (String yearMonth : new TreeSet<>(entry.getValue())) {
                        YearMonth ym = YearMonth.parse(yearMonth);
                        List<Long> dmIds = payslipMapper.selectDueDraftDmIds(
                                storeId, yearMonth, ym.atDay(1), ym.plusMonths(1).atDay(1), asOf);
                        if (dmIds != null && !dmIds.isEmpty()) {
                            refreshDraftsInternal(storeId, new TreeSet<>(dmIds),
                                    List.of(yearMonth), asOf, true);
                        }
                    }
                });
            } catch (Exception e) {
                log.warn("门店 {} 到期草稿刷新失败（已回滚该门店本次刷新）", storeId, e);
            }
        }
    }

    // ========== 计算核心 ==========

    private MonthContext loadMonthContext(Long storeId, LocalDate monthStart, LocalDate nextMonthStart,
                                          String yearMonth, LocalDateTime asOf) {
        MonthContext ctx = new MonthContext();
        ctx.yearMonth = yearMonth;
        ctx.monthStart = monthStart;
        ctx.nextMonthStart = nextMonthStart;
        ctx.asOf = asOf;
        ctx.schedules = scheduleMapper.selectDueForPayroll(storeId, monthStart, nextMonthStart, asOf);
        ctx.assignmentsBySchedule = new HashMap<>();
        ctx.sharesBySchedule = new HashMap<>();
        if (ctx.schedules.isEmpty()) {
            return ctx;
        }
        List<Long> scheduleIds = ctx.schedules.stream().map(Schedule::getScheduleId).collect(Collectors.toList());
        List<ScheduleCharacterAssignment> allAssignments = assignmentMapper.selectList(
                new LambdaQueryWrapper<ScheduleCharacterAssignment>()
                        .eq(ScheduleCharacterAssignment::getStoreId, storeId)
                        .in(ScheduleCharacterAssignment::getScheduleId, scheduleIds)
                        .orderByAsc(ScheduleCharacterAssignment::getScheduleId)
                        .orderByAsc(ScheduleCharacterAssignment::getDmId)
                        .orderByAsc(ScheduleCharacterAssignment::getAssignmentId));
        for (ScheduleCharacterAssignment a : allAssignments) {
            ctx.assignmentsBySchedule.computeIfAbsent(a.getScheduleId(), k -> new ArrayList<>()).add(a);
        }
        for (Schedule s : ctx.schedules) {
            List<ScheduleCharacterAssignment> list = ctx.assignmentsBySchedule.get(s.getScheduleId());
            if (list == null || list.isEmpty()) {
                throw incomplete("排班(ID=" + s.getScheduleId() + ") 没有有效角色分配");
            }
            Set<Long> eligibleDmIds = new TreeSet<>();
            for (ScheduleCharacterAssignment a : list) {
                if (!Objects.equals(a.getStoreId(), s.getStoreId())
                        || !Objects.equals(a.getScriptId(), s.getScriptId())) {
                    throw incomplete("排班(ID=" + s.getScheduleId() + ") 分配的门店/剧本不一致");
                }
                if (a.getPayCentsSnapshot() == null || a.getPayCentsSnapshot() < 0
                        || a.getRoleTypeSnapshot() == null || a.getNightEligibleSnapshot() == null
                        || !StringUtils.hasText(a.getCharacterNameSnapshot())) {
                    throw incomplete("排班(ID=" + s.getScheduleId() + ") 角色分配快照不完整");
                }
                if (Boolean.TRUE.equals(a.getNightEligibleSnapshot())) {
                    eligibleDmIds.add(a.getDmId());
                }
            }
            int pool = s.getNightPoolCents() != null ? s.getNightPoolCents() : 0;
            Map<Long, Integer> shares = calculator.distribute(pool, eligibleDmIds);
            long shareSum = shares.values().stream().mapToLong(Integer::longValue).sum();
            int nightExtra = s.getNightExtra() != null ? s.getNightExtra() : 0;
            if (shareSum != nightExtra) {
                throw incomplete("排班(ID=" + s.getScheduleId() + ") 修仙补贴分摊合计(" + shareSum
                        + ")与场次总额(" + nightExtra + ")不一致");
            }
            ctx.sharesBySchedule.put(s.getScheduleId(), shares);
        }
        return ctx;
    }

    private Computed computeForDm(DmStaff dm, MonthContext ctx, List<TieredBasePayConfig> tierConfigs,
                                  String yearMonth, long adjustmentCents) {
        Computed c = new Computed();
        c.details = new ArrayList<>();
        Long dmId = dm.getDmId();
        Set<Long> sessionSet = new HashSet<>();
        Set<LocalDate> daySet = new HashSet<>();
        long roleTotal = 0L;
        long nightTotal = 0L;
        int nightShiftCount = 0;

        for (Schedule s : ctx.schedules) {
            List<ScheduleCharacterAssignment> list = ctx.assignmentsBySchedule.get(s.getScheduleId());
            if (list == null) {
                continue;
            }
            LocalDateTime startsAt = LocalDateTime.of(s.getScheduleDate(), s.getStartTime());
            LocalDateTime endsAt = LocalDateTime.of(s.getEndDate(), s.getEndTime());
            for (ScheduleCharacterAssignment a : list) {
                if (!Objects.equals(a.getDmId(), dmId)) {
                    continue;
                }
                sessionSet.add(s.getScheduleId());
                daySet.add(s.getScheduleDate());
                int pay = a.getPayCentsSnapshot() != null ? a.getPayCentsSnapshot() : 0;
                roleTotal += pay;
                PayslipDetail d = baseDetail(DETAIL_TYPE_ROLE, pay, s, startsAt, endsAt);
                d.setAssignmentId(a.getAssignmentId());
                d.setScriptId(a.getScriptId());
                d.setCharacterId(a.getCharacterId());
                d.setCharacterNameSnapshot(a.getCharacterNameSnapshot());
                d.setRoleTypeSnapshot(a.getRoleTypeSnapshot());
                d.setScriptNameSnapshot(s.getScriptNameSnapshot());
                d.setDescription(s.getScriptNameSnapshot() + " " + a.getCharacterNameSnapshot() + " 角色工资");
                c.details.add(d);
            }
            Map<Long, Integer> shares = ctx.sharesBySchedule.get(s.getScheduleId());
            if (shares != null && shares.containsKey(dmId)) {
                int share = shares.get(dmId);
                if (share > 0) {
                    nightTotal += share;
                    nightShiftCount++;
                    PayslipDetail d = baseDetail(DETAIL_TYPE_NIGHT, share, s, startsAt, endsAt);
                    d.setDescription(s.getScriptNameSnapshot() + " 修仙补贴（第" + s.getNightTier()
                            + "档，总池" + MoneyUtil.centsToYuanStr(s.getNightPoolCents()) + "元，"
                            + s.getNightRecipientCount() + "人平分）");
                    c.details.add(d);
                }
            }
        }

        int sessionCount = sessionSet.size();
        int workDays = daySet.size();
        long basePay = resolveBasePay(tierConfigs, sessionCount);
        long seniority = dm.getSeniorityBonus() != null ? dm.getSeniorityBonus() : 0L;

        if (basePay > 0) {
            PayslipDetail d = new PayslipDetail();
            d.setDetailType(DETAIL_TYPE_BASE);
            d.setAmount((int) basePay);
            d.setDescription(yearMonth + " 阶梯底薪（出场" + sessionCount + "场）");
            c.details.add(d);
        }
        if (seniority > 0) {
            PayslipDetail d = new PayslipDetail();
            d.setDetailType(DETAIL_TYPE_SENIORITY);
            d.setAmount((int) seniority);
            d.setDescription(yearMonth + " 工龄奖");
            c.details.add(d);
        }
        c.sessionCount = sessionCount;
        c.workDays = workDays;
        c.nightShiftCount = nightShiftCount;
        c.basePay = basePay;
        c.rolePay = roleTotal;
        c.nightTotal = nightTotal;
        c.seniority = seniority;
        c.adjustment = adjustmentCents;
        c.total = basePay + roleTotal + nightTotal + seniority + adjustmentCents;
        return c;
    }

    private PayslipDetail baseDetail(int type, int amount, Schedule s,
                                     LocalDateTime startsAt, LocalDateTime endsAt) {
        PayslipDetail d = new PayslipDetail();
        d.setDetailType(type);
        d.setAmount(amount);
        d.setScheduleId(s.getScheduleId());
        d.setScriptId(s.getScriptId());
        d.setScriptNameSnapshot(s.getScriptNameSnapshot());
        d.setStartsAtSnapshot(startsAt);
        d.setEndsAtSnapshot(endsAt);
        d.setActualEndAtSnapshot(s.getActualEndAt());
        d.setRoomNameSnapshot(s.getRoomName());
        d.setNightTierSnapshot(s.getNightTier());
        d.setNightPoolSnapshot(s.getNightPoolCents());
        d.setRecipientCountSnapshot(s.getNightRecipientCount());
        return d;
    }

    private List<TieredBasePayConfig> loadTierConfigs(Long storeId) {
        List<TieredBasePayConfig> list = tieredBasePayConfigMapper.selectList(
                new LambdaQueryWrapper<TieredBasePayConfig>()
                        .eq(TieredBasePayConfig::getStoreId, storeId)
                        .orderByAsc(TieredBasePayConfig::getMinSessions));
        Set<Integer> seen = new HashSet<>();
        for (TieredBasePayConfig c : list) {
            if (c.getMinSessions() == null || !seen.add(c.getMinSessions())) {
                throw incomplete("阶梯底薪配置存在重复或无效的出场门槛");
            }
        }
        return list;
    }

    private long resolveBasePay(List<TieredBasePayConfig> configs, int sessionCount) {
        long result = 0L;
        int bestMin = Integer.MIN_VALUE;
        for (TieredBasePayConfig c : configs) {
            if (c.getMinSessions() != null && c.getMinSessions() <= sessionCount
                    && c.getMinSessions() > bestMin) {
                bestMin = c.getMinSessions();
                result = c.getBasePayCents() != null ? c.getBasePayCents() : 0L;
            }
        }
        return result;
    }

    private Payslip writeComputed(Payslip existing, Long dmId, Long storeId, String yearMonth,
                                  Computed c, LocalDateTime asOf, LocalDateTime now) {
        Long payslipId;
        int expectedVersion;
        if (existing == null) {
            Payslip fresh = new Payslip();
            fresh.setPayslipId(snowflakeIdUtil.nextId());
            fresh.setDmId(dmId);
            fresh.setStoreId(storeId);
            fresh.setYearMonth(yearMonth);
            fresh.setStatus(PayslipStatusEnum.DRAFT.getCode());
            fresh.setRowVersion(0);
            fresh.setWorkDays(0);
            fresh.setSessionCount(0);
            fresh.setNightShiftCount(0);
            fresh.setTotalBasePay(0L);
            fresh.setTotalRolePay(0L);
            fresh.setTotalNightExtra(0L);
            fresh.setTotalSeniorityBonus(0L);
            fresh.setTotalAdjustment(0L);
            fresh.setTotalAmount(0L);
            fresh.setCreatedAt(now);
            fresh.setUpdatedAt(now);
            payslipMapper.insert(fresh);
            payslipId = fresh.getPayslipId();
            expectedVersion = 0;
        } else {
            payslipId = existing.getPayslipId();
            expectedVersion = existing.getRowVersion() != null ? existing.getRowVersion() : 0;
            payslipDetailMapper.delete(new LambdaQueryWrapper<PayslipDetail>()
                    .eq(PayslipDetail::getPayslipId, payslipId)
                    .in(PayslipDetail::getDetailType, DETAIL_TYPE_BASE, DETAIL_TYPE_NIGHT,
                            DETAIL_TYPE_SENIORITY, DETAIL_TYPE_ROLE));
        }
        for (PayslipDetail d : c.details) {
            d.setDetailId(snowflakeIdUtil.nextId());
            d.setPayslipId(payslipId);
            d.setCreatedAt(now);
            d.setUpdatedAt(now);
            payslipDetailMapper.insert(d);
        }
        int updated = payslipMapper.update(null, new LambdaUpdateWrapper<Payslip>()
                .eq(Payslip::getPayslipId, payslipId)
                .eq(Payslip::getStoreId, storeId)
                .eq(Payslip::getStatus, PayslipStatusEnum.DRAFT.getCode())
                .eq(Payslip::getRowVersion, expectedVersion)
                .set(Payslip::getWorkDays, c.workDays)
                .set(Payslip::getSessionCount, c.sessionCount)
                .set(Payslip::getNightShiftCount, c.nightShiftCount)
                .set(Payslip::getTotalBasePay, c.basePay)
                .set(Payslip::getTotalRolePay, c.rolePay)
                .set(Payslip::getTotalNightExtra, c.nightTotal)
                .set(Payslip::getTotalSeniorityBonus, c.seniority)
                .set(Payslip::getTotalAdjustment, c.adjustment)
                .set(Payslip::getTotalAmount, c.total)
                .set(Payslip::getCalculatedAt, asOf)
                .set(Payslip::getUpdatedAt, now)
                .setSql("row_version = row_version + 1"));
        if (updated != 1) {
            throw new BusinessException(ErrorCode.STALE_VERSION.getCode(), "工资单已变化，请刷新后重试");
        }
        Payslip saved = payslipMapper.selectById(payslipId);
        return saved != null ? saved : existing;
    }

    private boolean isUnchanged(Payslip old, Computed computed, List<PayslipDetail> oldDetails) {
        if (!Objects.equals(old.getWorkDays(), computed.workDays)
                || !Objects.equals(old.getSessionCount(), computed.sessionCount)
                || !Objects.equals(old.getNightShiftCount(), computed.nightShiftCount)
                || !Objects.equals(nvl(old.getTotalBasePay()), computed.basePay)
                || !Objects.equals(nvl(old.getTotalRolePay()), computed.rolePay)
                || !Objects.equals(nvl(old.getTotalNightExtra()), computed.nightTotal)
                || !Objects.equals(nvl(old.getTotalSeniorityBonus()), computed.seniority)
                || !Objects.equals(nvl(old.getTotalAdjustment()), computed.adjustment)
                || !Objects.equals(nvl(old.getTotalAmount()), computed.total)) {
            return false;
        }
        List<PayslipDetail> filtered = oldDetails == null ? Collections.emptyList() : oldDetails.stream()
                .filter(d -> d.getDetailType() != null && (d.getDetailType() == DETAIL_TYPE_BASE
                        || d.getDetailType() == DETAIL_TYPE_NIGHT
                        || d.getDetailType() == DETAIL_TYPE_SENIORITY
                        || d.getDetailType() == DETAIL_TYPE_ROLE))
                .collect(Collectors.toList());
        if (filtered.size() != computed.details.size()) {
            return false;
        }
        Map<String, Integer> oldCounts = new HashMap<>();
        for (PayslipDetail d : filtered) {
            oldCounts.merge(signature(d), 1, Integer::sum);
        }
        for (PayslipDetail d : computed.details) {
            String key = signature(d);
            Integer cnt = oldCounts.get(key);
            if (cnt == null || cnt <= 0) {
                return false;
            }
            oldCounts.put(key, cnt - 1);
        }
        return true;
    }

    private String signature(PayslipDetail d) {
        return String.join("|",
                String.valueOf(d.getDetailType()),
                String.valueOf(d.getScheduleId()),
                String.valueOf(d.getAssignmentId()),
                String.valueOf(d.getAmount()),
                String.valueOf(d.getScriptId()),
                String.valueOf(d.getCharacterId()),
                String.valueOf(d.getCharacterNameSnapshot()),
                String.valueOf(d.getRoleTypeSnapshot()),
                String.valueOf(d.getScriptNameSnapshot()),
                String.valueOf(d.getStartsAtSnapshot()),
                String.valueOf(d.getEndsAtSnapshot()),
                String.valueOf(d.getActualEndAtSnapshot()),
                String.valueOf(d.getRoomNameSnapshot()),
                String.valueOf(d.getNightTierSnapshot()),
                String.valueOf(d.getNightPoolSnapshot()),
                String.valueOf(d.getRecipientCountSnapshot()),
                String.valueOf(d.getDescription()));
    }

    private Map<Long, Long> loadAdjustmentSums(List<Long> payslipIds) {
        Map<Long, Long> map = new HashMap<>();
        if (payslipIds == null || payslipIds.isEmpty()) {
            return map;
        }
        List<PayslipAdjustment> list = payslipAdjustmentMapper.selectList(
                new LambdaQueryWrapper<PayslipAdjustment>().in(PayslipAdjustment::getPayslipId, payslipIds));
        for (PayslipAdjustment a : list) {
            map.merge(a.getPayslipId(), a.getAmount() != null ? (long) a.getAmount() : 0L, Long::sum);
        }
        return map;
    }

    private Map<Long, List<PayslipDetail>> loadActiveDetails(List<Long> payslipIds) {
        Map<Long, List<PayslipDetail>> map = new HashMap<>();
        if (payslipIds == null || payslipIds.isEmpty()) {
            return map;
        }
        List<PayslipDetail> list = payslipDetailMapper.selectList(
                new LambdaQueryWrapper<PayslipDetail>().in(PayslipDetail::getPayslipId, payslipIds)
                        .in(PayslipDetail::getDetailType, DETAIL_TYPE_BASE, DETAIL_TYPE_NIGHT,
                                DETAIL_TYPE_SENIORITY, DETAIL_TYPE_ROLE));
        for (PayslipDetail d : list) {
            map.computeIfAbsent(d.getPayslipId(), k -> new ArrayList<>()).add(d);
        }
        return map;
    }

    private void validatePayslipInvariants(Payslip p) {
        List<PayslipDetail> details = payslipDetailMapper.selectList(
                new LambdaQueryWrapper<PayslipDetail>().eq(PayslipDetail::getPayslipId, p.getPayslipId()));
        long role = 0, night = 0, base = 0, seniority = 0;
        Set<Long> sessions = new HashSet<>();
        Set<LocalDate> days = new HashSet<>();
        for (PayslipDetail d : details) {
            if (d.getDetailType() == null) continue;
            switch (d.getDetailType()) {
                case DETAIL_TYPE_ROLE:
                    role += nvl(d.getAmount());
                    if (d.getScheduleId() != null) sessions.add(d.getScheduleId());
                    if (d.getStartsAtSnapshot() != null) days.add(d.getStartsAtSnapshot().toLocalDate());
                    break;
                case DETAIL_TYPE_NIGHT:
                    night += nvl(d.getAmount());
                    break;
                case DETAIL_TYPE_BASE:
                    base += nvl(d.getAmount());
                    break;
                case DETAIL_TYPE_SENIORITY:
                    seniority += nvl(d.getAmount());
                    break;
                default:
                    break;
            }
        }
        long adj = payslipAdjustmentMapper.sumActiveByPayslip(p.getPayslipId());
        long expectedTotal = base + role + night + seniority + adj;
        boolean bad = !Objects.equals(nvl(p.getTotalRolePay()), role)
                || !Objects.equals(nvl(p.getTotalNightExtra()), night)
                || !Objects.equals(nvl(p.getTotalBasePay()), base)
                || !Objects.equals(nvl(p.getTotalSeniorityBonus()), seniority)
                || !Objects.equals(nvl(p.getTotalAdjustment()), adj)
                || !Objects.equals(p.getSessionCount(), sessions.size())
                || !Objects.equals(p.getWorkDays(), days.size())
                || !Objects.equals(nvl(p.getTotalAmount()), expectedTotal);
        if (bad) {
            throw incomplete("工资单(ID=" + p.getPayslipId() + ") 明细合计与主单不一致，无法确认");
        }
    }

    private static long nvl(Long v) {
        return v != null ? v : 0L;
    }

    private static long nvl(Integer v) {
        return v != null ? v.longValue() : 0L;
    }

    private static BusinessException incomplete(String msg) {
        return new BusinessException(ErrorCode.PAYROLL_INCOMPLETE.getCode(), msg);
    }

    // ========== 响应映射 ==========

    private PayslipResponse toResponse(Payslip p, String dmName) {
        PayslipResponse r = new PayslipResponse();
        r.setPayslipId(p.getPayslipId());
        r.setDmId(p.getDmId());
        r.setDmName(dmName);
        r.setStoreId(p.getStoreId());
        r.setYearMonth(p.getYearMonth());
        r.setWorkDays(p.getWorkDays());
        r.setSessionCount(p.getSessionCount());
        r.setNightShiftCount(p.getNightShiftCount());
        r.setTotalBasePay(MoneyUtil.centsToYuanStr(nvl(p.getTotalBasePay())));
        r.setTotalRolePay(MoneyUtil.centsToYuanStr(nvl(p.getTotalRolePay())));
        r.setTotalNightExtra(MoneyUtil.centsToYuanStr(nvl(p.getTotalNightExtra())));
        r.setTotalSeniorityBonus(MoneyUtil.centsToYuanStr(nvl(p.getTotalSeniorityBonus())));
        r.setTotalAdjustment(MoneyUtil.centsToYuanStr(nvl(p.getTotalAdjustment())));
        r.setTotalAmount(MoneyUtil.centsToYuanStr(nvl(p.getTotalAmount())));
        r.setStatus(p.getStatus());
        r.setStatusText(statusText(p.getStatus()));
        r.setRowVersion(p.getRowVersion());
        r.setCalculatedAt(p.getCalculatedAt());
        r.setConfirmedBy(p.getConfirmedBy());
        r.setConfirmedAt(p.getConfirmedAt());
        r.setPaidAt(p.getPaidAt());
        r.setRemark(p.getRemark());
        r.setCreatedAt(p.getCreatedAt());
        return r;
    }

    private PayslipDetailResponse toDetailResponse(Payslip p, String dmName, Integer employmentType,
                                                    List<PayslipDetail> details, List<PayslipAdjustment> adjustments) {
        PayslipDetailResponse r = new PayslipDetailResponse();
        r.setPayslipId(p.getPayslipId());
        r.setDmId(p.getDmId());
        r.setDmName(dmName);
        r.setEmploymentType(employmentType);
        r.setStoreId(p.getStoreId());
        r.setYearMonth(p.getYearMonth());
        r.setWorkDays(p.getWorkDays());
        r.setSessionCount(p.getSessionCount());
        r.setNightShiftCount(p.getNightShiftCount());
        r.setTotalBasePay(MoneyUtil.centsToYuanStr(nvl(p.getTotalBasePay())));
        r.setTotalRolePay(MoneyUtil.centsToYuanStr(nvl(p.getTotalRolePay())));
        r.setTotalNightExtra(MoneyUtil.centsToYuanStr(nvl(p.getTotalNightExtra())));
        r.setTotalSeniorityBonus(MoneyUtil.centsToYuanStr(nvl(p.getTotalSeniorityBonus())));
        r.setTotalAdjustment(MoneyUtil.centsToYuanStr(nvl(p.getTotalAdjustment())));
        r.setTotalAmount(MoneyUtil.centsToYuanStr(nvl(p.getTotalAmount())));
        r.setStatus(p.getStatus());
        r.setStatusText(statusText(p.getStatus()));
        r.setRowVersion(p.getRowVersion());
        r.setCalculatedAt(p.getCalculatedAt());
        r.setConfirmedBy(p.getConfirmedBy());
        r.setConfirmedAt(p.getConfirmedAt());
        r.setPaidAt(p.getPaidAt());
        r.setRemark(p.getRemark());
        r.setCreatedAt(p.getCreatedAt());

        List<PayslipDetailResponse.PayslipDetailItem> items = new ArrayList<>();
        if (details != null) {
            for (PayslipDetail d : details) {
                PayslipDetailResponse.PayslipDetailItem item = new PayslipDetailResponse.PayslipDetailItem();
                item.setDetailId(d.getDetailId());
                item.setScheduleId(d.getScheduleId());
                item.setDetailType(d.getDetailType());
                item.setAmount(MoneyUtil.centsToYuanStr(d.getAmount() != null ? d.getAmount() : 0));
                item.setDescription(d.getDescription());
                item.setAssignmentId(d.getAssignmentId());
                item.setScriptId(d.getScriptId());
                item.setCharacterId(d.getCharacterId());
                item.setCharacterName(d.getCharacterNameSnapshot());
                item.setRoleType(d.getRoleTypeSnapshot());
                item.setRoleTypeName(roleTypeName(d.getRoleTypeSnapshot()));
                item.setScriptName(d.getScriptNameSnapshot());
                item.setStartsAt(d.getStartsAtSnapshot());
                item.setEndsAt(d.getEndsAtSnapshot());
                item.setActualEndAt(d.getActualEndAtSnapshot());
                if (d.getStartsAtSnapshot() != null) {
                    LocalDate date = d.getStartsAtSnapshot().toLocalDate();
                    item.setDate(date);
                    item.setScheduleDate(DateUtil.formatDate(date));
                    item.setStartTime(d.getStartsAtSnapshot().toLocalTime());
                }
                if (d.getEndsAtSnapshot() != null) {
                    item.setEndTime(d.getEndsAtSnapshot().toLocalTime());
                }
                item.setRoomName(d.getRoomNameSnapshot());
                item.setNightTier(d.getNightTierSnapshot());
                item.setNightPoolAmount(d.getNightPoolSnapshot() != null
                        ? MoneyUtil.centsToYuanStr(d.getNightPoolSnapshot()) : null);
                item.setRecipientCount(d.getRecipientCountSnapshot());
                boolean night = d.getNightTierSnapshot() != null
                        || Objects.equals(d.getDetailType(), DETAIL_TYPE_NIGHT);
                if (d.getStartsAtSnapshot() != null) {
                    item.setIsNightShift(night ? 1 : 0);
                    if (night) {
                        item.setNightShiftHours(computeHours(d.getStartsAtSnapshot().toLocalTime(),
                                d.getEndsAtSnapshot() != null ? d.getEndsAtSnapshot().toLocalTime() : null));
                    }
                }
                items.add(item);
            }
        }
        r.setDetails(items);

        List<PayslipDetailResponse.PayslipAdjustmentItem> adjItems = new ArrayList<>();
        if (adjustments != null) {
            for (PayslipAdjustment a : adjustments) {
                PayslipDetailResponse.PayslipAdjustmentItem item = new PayslipDetailResponse.PayslipAdjustmentItem();
                item.setAdjustmentId(a.getAdjustmentId());
                item.setAmount(MoneyUtil.centsToYuanStr(a.getAmount() != null ? a.getAmount() : 0));
                item.setReason(a.getReason());
                item.setApprovedBy(a.getApprovedBy());
                item.setCreatedAt(a.getCreatedAt());
                adjItems.add(item);
            }
        }
        r.setAdjustments(adjItems);
        return r;
    }

    private String statusText(Integer status) {
        if (status == null) return "";
        for (PayslipStatusEnum e : PayslipStatusEnum.values()) {
            if (e.getCode() == status) return e.getName();
        }
        return "";
    }

    private String roleTypeName(Integer roleType) {
        if (roleType == null) return null;
        switch (roleType) {
            case 1: return "主角";
            case 2: return "配角";
            case 3: return "客串";
            default: return null;
        }
    }

    private String computeHours(LocalTime start, LocalTime end) {
        if (start == null || end == null) return null;
        int minutes = (end.toSecondOfDay() - start.toSecondOfDay()) / 60;
        if (minutes < 0) {
            minutes += 24 * 60;
        }
        return String.format("%.1f", minutes / 60.0);
    }

    private static class MonthContext {
        String yearMonth;
        LocalDate monthStart;
        LocalDate nextMonthStart;
        LocalDateTime asOf;
        List<Schedule> schedules;
        Map<Long, List<ScheduleCharacterAssignment>> assignmentsBySchedule;
        Map<Long, Map<Long, Integer>> sharesBySchedule;
    }

    private static class Computed {
        List<PayslipDetail> details;
        int workDays;
        int sessionCount;
        int nightShiftCount;
        long basePay;
        long rolePay;
        long nightTotal;
        long seniority;
        long adjustment;
        long total;
    }
}
