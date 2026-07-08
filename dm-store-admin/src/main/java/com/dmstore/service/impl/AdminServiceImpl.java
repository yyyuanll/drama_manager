package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dmstore.dto.request.StoreUpdateRequest;
import com.dmstore.dto.response.MonthlySummaryResponse;
import com.dmstore.dto.response.StoreResponse;
import com.dmstore.dto.response.StoreStatsResponse;
import com.dmstore.entity.Expense;
import com.dmstore.entity.Member;
import com.dmstore.entity.Payslip;
import com.dmstore.entity.Schedule;
import com.dmstore.entity.Script;
import com.dmstore.entity.Store;
import com.dmstore.entity.SysUser;
import com.dmstore.entity.TransactionRecord;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ExpenseMapper;
import com.dmstore.mapper.MemberMapper;
import com.dmstore.mapper.PayslipMapper;
import com.dmstore.mapper.ScheduleMapper;
import com.dmstore.mapper.ScriptMapper;
import com.dmstore.mapper.StoreMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.mapper.TransactionRecordMapper;
import com.dmstore.service.AdminService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private static final DateTimeFormatter YM_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final StoreMapper storeMapper;
    private final MemberMapper memberMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final ScheduleMapper scheduleMapper;
    private final ScriptMapper scriptMapper;
    private final ExpenseMapper expenseMapper;
    private final PayslipMapper payslipMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;

    @Override
    public StoreStatsResponse getStoreStats() {
        Long storeId = getCurrentStoreId();
        StoreStatsResponse resp = new StoreStatsResponse();

        Long totalMembers = memberMapper.selectCount(new LambdaQueryWrapper<Member>()
                .eq(Member::getStoreId, storeId));
        resp.setTotalMembers(totalMembers);

        Long totalRechargeCents = 0L;
        List<Member> members = memberMapper.selectList(new LambdaQueryWrapper<Member>()
                .eq(Member::getStoreId, storeId)
                .select(Member::getTotalRecharge));
        for (Member m : members) {
            if (m.getTotalRecharge() != null) {
                totalRechargeCents += m.getTotalRecharge();
            }
        }
        resp.setTotalRevenue(MoneyUtil.centsToYuanStr(totalRechargeCents.intValue()));

        Long totalSessions = scheduleMapper.selectCount(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getStoreId, storeId));
        resp.setTotalSessions(totalSessions);

        Long activeScripts = scriptMapper.selectCount(new LambdaQueryWrapper<Script>()
                .eq(Script::getStoreId, storeId)
                .eq(Script::getStatus, 1));
        resp.setActiveScripts(activeScripts);

        List<Map<String, String>> monthlyRevenue = new ArrayList<>();
        LocalDate now = LocalDate.now();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = YearMonth.from(now).minusMonths(i);
            LocalDate start = ym.atDay(1);
            LocalDate end = ym.atEndOfMonth();

            Long monthRevenue = getMonthlyRevenue(storeId, start.atStartOfDay(), end.plusDays(1).atStartOfDay());
            Map<String, String> item = new LinkedHashMap<>();
            item.put("month", ym.format(YM_FORMAT));
            item.put("amount", MoneyUtil.centsToYuanStr(monthRevenue.intValue()));
            monthlyRevenue.add(item);
        }
        resp.setMonthlyRevenue(monthlyRevenue);

        return resp;
    }

    @Override
    public MonthlySummaryResponse getMonthlySummary(String yearMonth) {
        Long storeId = getCurrentStoreId();
        YearMonth ym = YearMonth.parse(yearMonth);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        LocalDateTime startDateTime = start.atStartOfDay();
        LocalDateTime endDateTime = end.plusDays(1).atStartOfDay();

        MonthlySummaryResponse resp = new MonthlySummaryResponse();
        resp.setYearMonth(yearMonth);

        Long monthRevenue = getMonthlyRevenue(storeId, startDateTime, endDateTime);
        resp.setTotalRevenue(MoneyUtil.centsToYuanStr(monthRevenue.intValue()));

        Integer totalExpenseCents = 0;
        List<Expense> expenses = expenseMapper.selectList(new LambdaQueryWrapper<Expense>()
                .eq(Expense::getStoreId, storeId)
                .ge(Expense::getExpenseDate, start)
                .le(Expense::getExpenseDate, end));
        for (Expense e : expenses) {
            if (e.getAmount() != null) {
                totalExpenseCents += e.getAmount();
            }
        }
        resp.setTotalExpense(MoneyUtil.centsToYuanStr(totalExpenseCents));

        Integer totalPayrollCents = 0;
        List<Payslip> payslips = payslipMapper.selectList(new LambdaQueryWrapper<Payslip>()
                .eq(Payslip::getStoreId, storeId)
                .eq(Payslip::getYearMonth, yearMonth));
        for (Payslip p : payslips) {
            if (p.getTotalAmount() != null) {
                totalPayrollCents += p.getTotalAmount();
            }
        }
        resp.setTotalPayroll(MoneyUtil.centsToYuanStr(totalPayrollCents));

        int profitCents = monthRevenue.intValue() - totalExpenseCents - totalPayrollCents;
        resp.setProfit(MoneyUtil.centsToYuanStr(profitCents));

        Long sessionCount = scheduleMapper.selectCount(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getStoreId, storeId)
                .ge(Schedule::getScheduleDate, start)
                .le(Schedule::getScheduleDate, end));
        resp.setSessionCount(sessionCount);

        Long newMemberCount = memberMapper.selectCount(new LambdaQueryWrapper<Member>()
                .eq(Member::getStoreId, storeId)
                .ge(Member::getCreatedAt, startDateTime)
                .lt(Member::getCreatedAt, endDateTime));
        resp.setNewMemberCount(newMemberCount);

        return resp;
    }

    @Override
    public StoreResponse getStoreInfo() {
        Long storeId = getCurrentStoreId();
        Store store = storeMapper.selectById(storeId);
        if (store == null) {
            throw new BusinessException(ErrorCode.STORE_NOT_FOUND);
        }
        return toStoreResponse(store);
    }

    @Override
    public void updateStoreInfo(StoreUpdateRequest request) {
        Long storeId = getCurrentStoreId();
        Store store = storeMapper.selectById(storeId);
        if (store == null) {
            throw new BusinessException(ErrorCode.STORE_NOT_FOUND);
        }
        if (request.getStoreName() != null) {
            store.setStoreName(request.getStoreName());
        }
        if (request.getAddress() != null) {
            store.setAddress(request.getAddress());
        }
        if (request.getContactPhone() != null) {
            store.setContactPhone(request.getContactPhone());
        }
        if (request.getBusinessHours() != null) {
            store.setBusinessHours(request.getBusinessHours());
        }
        store.setUpdatedAt(LocalDateTime.now());
        storeMapper.updateById(store);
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

    private Long getMonthlyRevenue(Long storeId, LocalDateTime start, LocalDateTime end) {
        List<TransactionRecord> records = transactionRecordMapper.selectList(
                new LambdaQueryWrapper<TransactionRecord>()
                        .eq(TransactionRecord::getStoreId, storeId)
                        .in(TransactionRecord::getTransType, 1, 4)
                        .ge(TransactionRecord::getCreatedAt, start)
                        .lt(TransactionRecord::getCreatedAt, end));
        long total = 0L;
        for (TransactionRecord r : records) {
            if (r.getAmount() != null) {
                total += r.getAmount();
            }
        }
        return total;
    }

    private StoreResponse toStoreResponse(Store store) {
        StoreResponse r = new StoreResponse();
        r.setStoreId(store.getStoreId());
        r.setStoreName(store.getStoreName());
        r.setAddress(store.getAddress());
        r.setContactPhone(store.getContactPhone());
        r.setBusinessHours(store.getBusinessHours());
        r.setStatus(store.getStatus());
        r.setCreatedAt(store.getCreatedAt());
        return r;
    }
}
