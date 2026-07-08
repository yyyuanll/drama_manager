package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.AdjustmentRequest;
import com.dmstore.dto.request.PayrollGenerateRequest;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.PayslipDetailResponse;
import com.dmstore.dto.response.PayslipResponse;
import com.dmstore.entity.DmStaff;
import com.dmstore.entity.Payslip;
import com.dmstore.entity.PayslipAdjustment;
import com.dmstore.entity.PayslipDetail;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.Script;
import com.dmstore.entity.SysUser;
import com.dmstore.enums.PayslipStatusEnum;
import com.dmstore.enums.ScheduleStatusEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.DmStaffMapper;
import com.dmstore.mapper.PayslipAdjustmentMapper;
import com.dmstore.mapper.PayslipDetailMapper;
import com.dmstore.mapper.PayslipMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.PayrollService;
import com.dmstore.service.TieredBasePayConfigService;
import org.springframework.util.StringUtils;

import com.dmstore.util.DateUtil;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PayrollServiceImpl implements PayrollService {

    private static final int DETAIL_TYPE_BASE = 1;
    private static final int DETAIL_TYPE_LEAD = 2;
    private static final int DETAIL_TYPE_SUPPORT = 3;
    private static final int DETAIL_TYPE_CAMEO = 4;
    private static final int DETAIL_TYPE_NIGHT = 5;
    private static final int DETAIL_TYPE_SENIORITY = 6;

    private final PayslipMapper payslipMapper;
    private final PayslipDetailMapper payslipDetailMapper;
    private final PayslipAdjustmentMapper payslipAdjustmentMapper;
    private final DmStaffMapper dmStaffMapper;
    private final ScheduleMapper scheduleMapper;
    private final ScriptMapper scriptMapper;
    private final SysUserMapper sysUserMapper;
    private final TieredBasePayConfigService tieredBasePayConfigService;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public List<PayslipResponse> generate(PayrollGenerateRequest request) {
        Long storeId = getCurrentStoreId();
        String yearMonth = request.getYearMonth();
        YearMonth ym = YearMonth.parse(yearMonth);
        LocalDate startDate = ym.atDay(1);
        LocalDate endDate = ym.atEndOfMonth();

        List<DmStaff> activeDms = dmStaffMapper.selectList(new LambdaQueryWrapper<DmStaff>()
                .eq(DmStaff::getStoreId, storeId)
                .eq(DmStaff::getStatus, 1));
        if (activeDms.isEmpty()) {
            return Collections.emptyList();
        }

        // 若指定了 DM，则仅处理该 DM（覆盖重建）；否则全店生成（已存在则跳过）
        boolean singleDmMode = request.getDmId() != null;
        if (singleDmMode) {
            activeDms = activeDms.stream()
                    .filter(d -> d.getDmId().equals(request.getDmId()))
                    .collect(Collectors.toList());
            if (activeDms.isEmpty()) {
                throw new BusinessException(ErrorCode.DM_NOT_FOUND);
            }
        }

        // 仅统计未取消的排班（取消不计费）
        List<Schedule> allSchedules = scheduleMapper.selectList(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getStoreId, storeId)
                .ge(Schedule::getScheduleDate, startDate)
                .le(Schedule::getScheduleDate, endDate)
                .ne(Schedule::getStatus, ScheduleStatusEnum.CANCELLED.getCode()));
        Set<Long> scriptIds = allSchedules.stream()
                .map(Schedule::getScriptId)
                .filter(id -> id != null)
                .collect(Collectors.toSet());
        Map<Long, Script> scriptMap = Collections.emptyMap();
        if (!scriptIds.isEmpty()) {
            List<Script> scripts = scriptMapper.selectBatchIds(scriptIds);
            scriptMap = scripts.stream().collect(Collectors.toMap(Script::getScriptId, Function.identity()));
        }

        List<PayslipResponse> results = new ArrayList<>();

        for (DmStaff dm : activeDms) {
            Long dmId = dm.getDmId();

            // 已存在处理：单DM模式覆盖重建（就地更新，避免 uk_dm_month 唯一约束冲突）；全店模式跳过
            Payslip existing = payslipMapper.selectOne(new LambdaQueryWrapper<Payslip>()
                    .eq(Payslip::getDmId, dmId)
                    .eq(Payslip::getStoreId, storeId)
                    .eq(Payslip::getYearMonth, yearMonth));
            boolean overwrite = false;
            if (existing != null) {
                if (singleDmMode) {
                    // 软删除旧明细与调整，复用原工资单行做就地更新
                    payslipDetailMapper.delete(new LambdaQueryWrapper<PayslipDetail>()
                            .eq(PayslipDetail::getPayslipId, existing.getPayslipId()));
                    payslipAdjustmentMapper.delete(new LambdaQueryWrapper<PayslipAdjustment>()
                            .eq(PayslipAdjustment::getPayslipId, existing.getPayslipId()));
                    overwrite = true;
                } else {
                    log.warn("DM {} (id={}) 在 {} 的工资单已存在，跳过生成", dm.getName(), dmId, yearMonth);
                    continue;
                }
            }

            int totalLeadPay = 0;
            int totalSupportPay = 0;
            int totalCameoPay = 0;
            int totalNightExtra = 0;
            int nightShiftCount = 0;
            int sessionCount = 0; // 出场次数
            Set<LocalDate> involvedDates = new HashSet<>();
            List<PayslipDetail> detailList = new ArrayList<>();

            for (Schedule schedule : allSchedules) {
                Script script = scriptMap.get(schedule.getScriptId());
                int leadPay = script != null && script.getLeadPay() != null ? script.getLeadPay() : 0;
                int supportPay = script != null && script.getSupportPay() != null ? script.getSupportPay() : 0;
                int cameoPay = script != null && script.getCameoPay() != null ? script.getCameoPay() : 0;
                String dateStr = DateUtil.formatDate(schedule.getScheduleDate());

                boolean isLead = schedule.getLeadDmId() != null && schedule.getLeadDmId().equals(dmId);
                boolean isSupport = isInCommaList(schedule.getSupportDmIds(), dmId);
                boolean isCameo = isInCommaList(schedule.getCameoDmIds(), dmId);
                boolean dmInvolved = isLead || isSupport || isCameo;
                if (!dmInvolved) {
                    continue;
                }

                sessionCount++;
                involvedDates.add(schedule.getScheduleDate());

                if (isLead) {
                    totalLeadPay += leadPay;
                    detailList.add(buildDetail(null, schedule.getScheduleId(),
                            DETAIL_TYPE_LEAD, leadPay, dateStr + " 主持费"));
                }
                if (isSupport) {
                    totalSupportPay += supportPay;
                    detailList.add(buildDetail(null, schedule.getScheduleId(),
                            DETAIL_TYPE_SUPPORT, supportPay, dateStr + " 辅佐费"));
                }
                if (isCameo) {
                    totalCameoPay += cameoPay;
                    detailList.add(buildDetail(null, schedule.getScheduleId(),
                            DETAIL_TYPE_CAMEO, cameoPay, dateStr + " 客串费"));
                }

                // 修仙补贴仅计入主角DM，避免同场多DM重复计费
                if (isLead && schedule.getIsNightShift() != null && schedule.getIsNightShift() == 1) {
                    nightShiftCount++;
                    int nightExtra = schedule.getNightExtra() != null ? schedule.getNightExtra() : 0;
                    totalNightExtra += nightExtra;
                    detailList.add(buildDetail(null, schedule.getScheduleId(),
                            DETAIL_TYPE_NIGHT, nightExtra, dateStr + " 修仙补贴"));
                }
            }

            // 阶梯底薪：按当月出场次数匹配档位
            int totalBasePay = tieredBasePayConfigService.resolveBasePay(storeId, sessionCount);
            int workDays = involvedDates.size();
            int totalSeniorityBonus = dm.getSeniorityBonus() != null ? dm.getSeniorityBonus() : 0;

            Payslip payslip = overwrite ? existing : new Payslip();
            if (overwrite) {
                payslip.setStatus(PayslipStatusEnum.DRAFT.getCode());
                payslip.setConfirmedBy(null);
                payslip.setConfirmedAt(null);
                payslip.setPaidAt(null);
            } else {
                payslip.setPayslipId(snowflakeIdUtil.nextId());
                payslip.setDmId(dmId);
                payslip.setStoreId(storeId);
                payslip.setYearMonth(yearMonth);
                payslip.setCreatedAt(LocalDateTime.now());
            }
            payslip.setWorkDays(workDays);
            payslip.setNightShiftCount(nightShiftCount);
            payslip.setTotalBasePay(totalBasePay);
            payslip.setTotalLeadPay(totalLeadPay);
            payslip.setTotalSupportPay(totalSupportPay);
            payslip.setTotalCameoPay(totalCameoPay);
            payslip.setTotalNightExtra(totalNightExtra);
            payslip.setTotalSeniorityBonus(totalSeniorityBonus);
            payslip.setTotalAdjustment(0);
            payslip.setTotalAmount(totalBasePay + totalLeadPay + totalSupportPay
                    + totalCameoPay + totalNightExtra + totalSeniorityBonus);
            payslip.setUpdatedAt(LocalDateTime.now());
            if (overwrite) {
                payslipMapper.updateById(payslip);
            } else {
                payslipMapper.insert(payslip);
            }

            // base pay detail
            if (totalBasePay > 0) {
                String baseDesc = yearMonth + " 基础工资（出场" + sessionCount + "场）";
                detailList.add(buildDetail(payslip.getPayslipId(), null,
                        DETAIL_TYPE_BASE, totalBasePay, baseDesc));
            }
            // seniority bonus detail
            if (totalSeniorityBonus > 0) {
                detailList.add(buildDetail(payslip.getPayslipId(), null,
                        DETAIL_TYPE_SENIORITY, totalSeniorityBonus, yearMonth + " 工龄奖金"));
            }

            // set payslipId and save all details
            for (PayslipDetail detail : detailList) {
                if (detail.getPayslipId() == null) {
                    detail.setPayslipId(payslip.getPayslipId());
                }
                detail.setCreatedAt(LocalDateTime.now());
                detail.setUpdatedAt(LocalDateTime.now());
                payslipDetailMapper.insert(detail);
            }

            results.add(toResponse(payslip, dm.getName()));
        }

        return results;
    }

    @Override
    public PageResult<PayslipResponse> list(String yearMonth, Integer page, Integer size) {
        Long storeId = getCurrentStoreId();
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
        List<DmStaff> dms = dmStaffMapper.selectBatchIds(dmIds);
        Map<Long, String> dmNameMap = dms.stream().collect(Collectors.toMap(DmStaff::getDmId, DmStaff::getName));

        List<PayslipResponse> records = result.getRecords().stream()
                .map(p -> toResponse(p, dmNameMap.getOrDefault(p.getDmId(), "")))
                .collect(Collectors.toList());

        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public PayslipDetailResponse getDetail(Long payslipId) {
        Payslip payslip = payslipMapper.selectById(payslipId);
        if (payslip == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }

        DmStaff dm = dmStaffMapper.selectById(payslip.getDmId());
        String dmName = dm != null ? dm.getName() : "";
        Integer employmentType = dm != null ? dm.getEmploymentType() : null;

        List<PayslipDetail> details = payslipDetailMapper.selectList(
                new LambdaQueryWrapper<PayslipDetail>().eq(PayslipDetail::getPayslipId, payslipId));
        List<PayslipAdjustment> adjustments = payslipAdjustmentMapper.selectList(
                new LambdaQueryWrapper<PayslipAdjustment>().eq(PayslipAdjustment::getPayslipId, payslipId));

        return toDetailResponse(payslip, dmName, employmentType, details, adjustments);
    }

    @Override
    @Transactional
    public void confirm(List<Long> payslipIds) {
        List<Payslip> payslips = payslipMapper.selectBatchIds(payslipIds);
        for (Payslip p : payslips) {
            if (p.getStatus() != PayslipStatusEnum.DRAFT.getCode()) {
                throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
            }
            p.setStatus(PayslipStatusEnum.CONFIRMED.getCode());
            p.setConfirmedBy(securityUtil.getCurrentUserId());
            p.setConfirmedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            payslipMapper.updateById(p);
        }
    }

    @Override
    @Transactional
    public void markPaid(Long payslipId) {
        Payslip payslip = payslipMapper.selectById(payslipId);
        if (payslip == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        if (payslip.getStatus() != PayslipStatusEnum.CONFIRMED.getCode()) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
        }
        payslip.setStatus(PayslipStatusEnum.PAID.getCode());
        payslip.setPaidAt(LocalDateTime.now());
        payslip.setUpdatedAt(LocalDateTime.now());
        payslipMapper.updateById(payslip);
    }

    @Override
    @Transactional
    public void addAdjustment(Long payslipId, AdjustmentRequest request) {
        Payslip payslip = payslipMapper.selectById(payslipId);
        if (payslip == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        if (payslip.getStatus() != PayslipStatusEnum.DRAFT.getCode()) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
        }

        int amountCents = MoneyUtil.yuanToCents(request.getAmount());

        PayslipAdjustment adjustment = new PayslipAdjustment();
        adjustment.setAdjustmentId(snowflakeIdUtil.nextId());
        adjustment.setPayslipId(payslipId);
        adjustment.setAmount(amountCents);
        adjustment.setReason(request.getReason());
        adjustment.setApprovedBy(securityUtil.getCurrentUserId());
        adjustment.setCreatedAt(LocalDateTime.now());
        adjustment.setUpdatedAt(LocalDateTime.now());
        payslipAdjustmentMapper.insert(adjustment);

        int currentAdj = payslip.getTotalAdjustment() != null ? payslip.getTotalAdjustment() : 0;
        int currentTotal = payslip.getTotalAmount() != null ? payslip.getTotalAmount() : 0;
        payslip.setTotalAdjustment(currentAdj + amountCents);
        payslip.setTotalAmount(currentTotal + amountCents);
        payslip.setUpdatedAt(LocalDateTime.now());
        payslipMapper.updateById(payslip);
    }

    @Override
    @Transactional
    public void removeAdjustment(Long payslipId, Long adjustmentId) {
        Payslip payslip = payslipMapper.selectById(payslipId);
        if (payslip == null) {
            throw new BusinessException(ErrorCode.PAYSLIP_NOT_FOUND);
        }
        if (payslip.getStatus() != PayslipStatusEnum.DRAFT.getCode()) {
            throw new BusinessException(ErrorCode.PAYSLIP_ALREADY_CONFIRMED);
        }

        PayslipAdjustment adjustment = payslipAdjustmentMapper.selectById(adjustmentId);
        if (adjustment == null || !adjustment.getPayslipId().equals(payslipId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        int currentAdj = payslip.getTotalAdjustment() != null ? payslip.getTotalAdjustment() : 0;
        int currentTotal = payslip.getTotalAmount() != null ? payslip.getTotalAmount() : 0;
        int adjAmount = adjustment.getAmount() != null ? adjustment.getAmount() : 0;
        payslip.setTotalAdjustment(currentAdj - adjAmount);
        payslip.setTotalAmount(currentTotal - adjAmount);
        payslip.setUpdatedAt(LocalDateTime.now());
        payslipMapper.updateById(payslip);

        payslipAdjustmentMapper.deleteById(adjustmentId);
    }

    private Long getCurrentStoreId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || user.getStoreId() == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return user.getStoreId();
    }

    private boolean isInCommaList(String commaSeparatedIds, Long dmId) {
        if (commaSeparatedIds == null || commaSeparatedIds.isBlank()) {
            return false;
        }
        return Arrays.stream(commaSeparatedIds.split(","))
                .map(String::trim)
                .anyMatch(s -> s.equals(String.valueOf(dmId)));
    }

    private PayslipDetail buildDetail(Long payslipId, Long scheduleId, int detailType, int amount, String description) {
        PayslipDetail detail = new PayslipDetail();
        detail.setDetailId(snowflakeIdUtil.nextId());
        detail.setPayslipId(payslipId);
        detail.setScheduleId(scheduleId);
        detail.setDetailType(detailType);
        detail.setAmount(amount);
        detail.setDescription(description);
        return detail;
    }

    private PayslipResponse toResponse(Payslip p, String dmName) {
        PayslipResponse r = new PayslipResponse();
        r.setPayslipId(p.getPayslipId());
        r.setDmId(p.getDmId());
        r.setDmName(dmName);
        r.setStoreId(p.getStoreId());
        r.setYearMonth(p.getYearMonth());
        r.setWorkDays(p.getWorkDays());
        r.setNightShiftCount(p.getNightShiftCount());
        r.setTotalBasePay(MoneyUtil.centsToYuanStr(p.getTotalBasePay() != null ? p.getTotalBasePay() : 0));
        r.setTotalLeadPay(MoneyUtil.centsToYuanStr(p.getTotalLeadPay() != null ? p.getTotalLeadPay() : 0));
        r.setTotalSupportPay(MoneyUtil.centsToYuanStr(p.getTotalSupportPay() != null ? p.getTotalSupportPay() : 0));
        r.setTotalCameoPay(MoneyUtil.centsToYuanStr(p.getTotalCameoPay() != null ? p.getTotalCameoPay() : 0));
        r.setTotalNightExtra(MoneyUtil.centsToYuanStr(p.getTotalNightExtra() != null ? p.getTotalNightExtra() : 0));
        r.setTotalSeniorityBonus(MoneyUtil.centsToYuanStr(p.getTotalSeniorityBonus() != null ? p.getTotalSeniorityBonus() : 0));
        r.setTotalAdjustment(MoneyUtil.centsToYuanStr(p.getTotalAdjustment() != null ? p.getTotalAdjustment() : 0));
        r.setTotalAmount(MoneyUtil.centsToYuanStr(p.getTotalAmount() != null ? p.getTotalAmount() : 0));
        r.setStatus(p.getStatus());
        r.setStatusText(getStatusText(p.getStatus()));
        r.setConfirmedBy(p.getConfirmedBy());
        r.setConfirmedAt(p.getConfirmedAt());
        r.setPaidAt(p.getPaidAt());
        r.setRemark(p.getRemark());
        r.setCreatedAt(p.getCreatedAt());
        return r;
    }

    private PayslipDetailResponse toDetailResponse(Payslip p, String dmName, Integer employmentType,
                                                    List<PayslipDetail> details,
                                                    List<PayslipAdjustment> adjustments) {
        PayslipDetailResponse r = new PayslipDetailResponse();
        r.setPayslipId(p.getPayslipId());
        r.setDmId(p.getDmId());
        r.setDmName(dmName);
        r.setEmploymentType(employmentType);
        r.setStoreId(p.getStoreId());
        r.setYearMonth(p.getYearMonth());
        r.setWorkDays(p.getWorkDays());
        r.setNightShiftCount(p.getNightShiftCount());
        r.setTotalBasePay(MoneyUtil.centsToYuanStr(p.getTotalBasePay() != null ? p.getTotalBasePay() : 0));
        r.setTotalLeadPay(MoneyUtil.centsToYuanStr(p.getTotalLeadPay() != null ? p.getTotalLeadPay() : 0));
        r.setTotalSupportPay(MoneyUtil.centsToYuanStr(p.getTotalSupportPay() != null ? p.getTotalSupportPay() : 0));
        r.setTotalCameoPay(MoneyUtil.centsToYuanStr(p.getTotalCameoPay() != null ? p.getTotalCameoPay() : 0));
        r.setTotalNightExtra(MoneyUtil.centsToYuanStr(p.getTotalNightExtra() != null ? p.getTotalNightExtra() : 0));
        r.setTotalSeniorityBonus(MoneyUtil.centsToYuanStr(p.getTotalSeniorityBonus() != null ? p.getTotalSeniorityBonus() : 0));
        r.setTotalAdjustment(MoneyUtil.centsToYuanStr(p.getTotalAdjustment() != null ? p.getTotalAdjustment() : 0));
        r.setTotalAmount(MoneyUtil.centsToYuanStr(p.getTotalAmount() != null ? p.getTotalAmount() : 0));
        r.setStatus(p.getStatus());
        r.setStatusText(getStatusText(p.getStatus()));
        r.setConfirmedBy(p.getConfirmedBy());
        r.setConfirmedAt(p.getConfirmedAt());
        r.setPaidAt(p.getPaidAt());
        r.setRemark(p.getRemark());
        r.setCreatedAt(p.getCreatedAt());

        List<PayslipDetailResponse.PayslipDetailItem> detailItems = new ArrayList<>();
        if (details != null) {
            // 批量加载关联排班与剧本
            Set<Long> scheduleIds = details.stream()
                    .map(PayslipDetail::getScheduleId)
                    .filter(java.util.Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, Schedule> scheduleMap = Collections.emptyMap();
            if (!scheduleIds.isEmpty()) {
                scheduleMap = scheduleMapper.selectBatchIds(scheduleIds).stream()
                        .collect(Collectors.toMap(Schedule::getScheduleId, Function.identity()));
            }
            Set<Long> scriptIds = scheduleMap.values().stream()
                    .map(Schedule::getScriptId)
                    .filter(java.util.Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, Script> scriptMap = Collections.emptyMap();
            if (!scriptIds.isEmpty()) {
                scriptMap = scriptMapper.selectBatchIds(scriptIds).stream()
                        .collect(Collectors.toMap(Script::getScriptId, Function.identity()));
            }

            for (PayslipDetail d : details) {
                PayslipDetailResponse.PayslipDetailItem item = new PayslipDetailResponse.PayslipDetailItem();
                item.setDetailId(d.getDetailId());
                item.setScheduleId(d.getScheduleId());
                item.setDetailType(d.getDetailType());
                item.setAmount(MoneyUtil.centsToYuanStr(d.getAmount() != null ? d.getAmount() : 0));
                item.setDescription(d.getDescription());

                // 由 detailType 反推角色类型
                Integer roleType = roleTypeFromDetailType(d.getDetailType());
                item.setRoleType(roleType);
                item.setRoleTypeName(roleTypeName(roleType));

                if (d.getScheduleId() != null) {
                    Schedule s = scheduleMap.get(d.getScheduleId());
                    if (s != null) {
                        item.setScheduleDate(s.getScheduleDate());
                        item.setStartTime(s.getStartTime());
                        item.setEndTime(s.getEndTime());
                        item.setRoomName(s.getRoomName());
                        item.setIsNightShift(s.getIsNightShift());
                        if (s.getIsNightShift() != null && s.getIsNightShift() == 1) {
                            item.setNightShiftHours(computeHours(s.getStartTime(), s.getEndTime()));
                        }
                        if (s.getScriptId() != null) {
                            Script sc = scriptMap.get(s.getScriptId());
                            if (sc != null) {
                                item.setScriptName(sc.getName());
                            }
                        }
                    }
                }
                detailItems.add(item);
            }
        }
        r.setDetails(detailItems);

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

    private String getStatusText(Integer status) {
        if (status == null) return "";
        for (PayslipStatusEnum e : PayslipStatusEnum.values()) {
            if (e.getCode() == status) return e.getName();
        }
        return "";
    }

    /** 由明细类型反推角色类型：LEAD→1, SUPPORT→2, CAMEO→3，其余返回 null */
    private Integer roleTypeFromDetailType(Integer detailType) {
        if (detailType == null) return null;
        switch (detailType) {
            case DETAIL_TYPE_LEAD: return 1;
            case DETAIL_TYPE_SUPPORT: return 2;
            case DETAIL_TYPE_CAMEO: return 3;
            default: return null;
        }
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

    /** 计算时长（小时，保留1位），处理跨午夜情况 */
    private String computeHours(LocalTime start, LocalTime end) {
        if (start == null || end == null) return null;
        int minutes = (end.toSecondOfDay() - start.toSecondOfDay()) / 60;
        if (minutes < 0) {
            minutes += 24 * 60; // 跨午夜
        }
        double hours = minutes / 60.0;
        return String.format("%.1f", hours);
    }
}
