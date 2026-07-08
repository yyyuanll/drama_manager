package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.ExpenseCreateRequest;
import com.dmstore.dto.response.ExpenseResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.entity.Expense;
import com.dmstore.entity.SysUser;
import com.dmstore.enums.ExpenseTypeEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.ExpenseMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.ExpenseService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExpenseServiceImpl implements ExpenseService {

    private final ExpenseMapper expenseMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    public PageResult<ExpenseResponse> list(Integer expenseType,
                                            LocalDate startDate, LocalDate endDate,
                                            Integer page, Integer size) {
        Long storeId = getCurrentStoreId();
        LambdaQueryWrapper<Expense> wrapper = new LambdaQueryWrapper<Expense>()
                .eq(Expense::getStoreId, storeId);
        if (expenseType != null) {
            wrapper.eq(Expense::getExpenseType, expenseType);
        }
        if (startDate != null) {
            wrapper.ge(Expense::getExpenseDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(Expense::getExpenseDate, endDate);
        }
        wrapper.orderByDesc(Expense::getExpenseDate);

        Page<Expense> mpPage = new Page<>(page != null ? page : 1, size != null ? size : 20);
        Page<Expense> result = expenseMapper.selectPage(mpPage, wrapper);

        if (result.getRecords().isEmpty()) {
            return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), Collections.emptyList());
        }

        Set<Long> userIds = result.getRecords().stream()
                .map(Expense::getCreatedBy).collect(Collectors.toSet());
        final Map<Long, String> userNameMap;
        if (!userIds.isEmpty()) {
            List<SysUser> users = sysUserMapper.selectBatchIds(userIds);
            userNameMap = users.stream().collect(Collectors.toMap(SysUser::getUserId, u ->
                    u.getRealName() != null ? u.getRealName() : u.getUsername()));
        } else {
            userNameMap = Collections.emptyMap();
        }

        List<ExpenseResponse> records = result.getRecords().stream()
                .map(e -> toResponse(e, userNameMap.getOrDefault(e.getCreatedBy(), "")))
                .collect(Collectors.toList());

        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public ExpenseResponse getById(Long id) {
        Expense expense = expenseMapper.selectById(id);
        if (expense == null) {
            throw new BusinessException(ErrorCode.EXPENSE_NOT_FOUND);
        }
        String createdByName = "";
        if (expense.getCreatedBy() != null) {
            SysUser user = sysUserMapper.selectById(expense.getCreatedBy());
            if (user != null) {
                createdByName = user.getRealName() != null ? user.getRealName() : user.getUsername();
            }
        }
        return toResponse(expense, createdByName);
    }

    @Override
    @Transactional
    public ExpenseResponse create(ExpenseCreateRequest request) {
        Long storeId = getCurrentStoreId();
        Expense expense = new Expense();
        expense.setExpenseId(snowflakeIdUtil.nextId());
        expense.setStoreId(storeId);
        expense.setExpenseType(request.getExpenseType());
        expense.setAmount(MoneyUtil.yuanToCents(request.getAmount()));
        expense.setExpenseDate(request.getExpenseDate());
        expense.setDescription(request.getDescription());
        expense.setPayee(request.getPayee());
        expense.setCreatedBy(securityUtil.getCurrentUserId());
        expense.setCreatedAt(LocalDateTime.now());
        expense.setUpdatedAt(LocalDateTime.now());
        expenseMapper.insert(expense);

        Long currentUserId = securityUtil.getCurrentUserId();
        String createdByName = "";
        if (currentUserId != null) {
            SysUser user = sysUserMapper.selectById(currentUserId);
            if (user != null) {
                createdByName = user.getRealName() != null ? user.getRealName() : user.getUsername();
            }
        }
        return toResponse(expense, createdByName);
    }

    @Override
    @Transactional
    public ExpenseResponse update(Long id, ExpenseCreateRequest request) {
        Expense expense = expenseMapper.selectById(id);
        if (expense == null) {
            throw new BusinessException(ErrorCode.EXPENSE_NOT_FOUND);
        }
        expense.setExpenseType(request.getExpenseType());
        expense.setAmount(MoneyUtil.yuanToCents(request.getAmount()));
        expense.setExpenseDate(request.getExpenseDate());
        expense.setDescription(request.getDescription());
        expense.setPayee(request.getPayee());
        expense.setUpdatedAt(LocalDateTime.now());
        expenseMapper.updateById(expense);

        String createdByName = "";
        if (expense.getCreatedBy() != null) {
            SysUser user = sysUserMapper.selectById(expense.getCreatedBy());
            if (user != null) {
                createdByName = user.getRealName() != null ? user.getRealName() : user.getUsername();
            }
        }
        return toResponse(expense, createdByName);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Expense expense = expenseMapper.selectById(id);
        if (expense == null) {
            throw new BusinessException(ErrorCode.EXPENSE_NOT_FOUND);
        }
        expenseMapper.deleteById(id);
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

    private ExpenseResponse toResponse(Expense e, String createdByName) {
        ExpenseResponse r = new ExpenseResponse();
        r.setExpenseId(e.getExpenseId());
        r.setStoreId(e.getStoreId());
        r.setExpenseType(e.getExpenseType());
        r.setExpenseTypeText(getExpenseTypeText(e.getExpenseType()));
        r.setAmount(MoneyUtil.centsToYuanStr(e.getAmount() != null ? e.getAmount() : 0));
        r.setExpenseDate(e.getExpenseDate());
        r.setDescription(e.getDescription());
        r.setPayee(e.getPayee());
        r.setCreatedBy(e.getCreatedBy());
        r.setCreatedByName(createdByName);
        r.setCreatedAt(e.getCreatedAt());
        return r;
    }

    private String getExpenseTypeText(Integer type) {
        if (type == null) return "";
        for (ExpenseTypeEnum e : ExpenseTypeEnum.values()) {
            if (e.getCode() == type) return e.getName();
        }
        return "";
    }
}
