package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.request.MemberCreateRequest;
import com.dmstore.dto.request.MemberDeductRequest;
import com.dmstore.dto.request.MemberQueryRequest;
import com.dmstore.dto.request.MemberRechargeRequest;
import com.dmstore.dto.response.MemberDetailResponse;
import com.dmstore.dto.response.MemberResponse;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.TransactionResponse;
import com.dmstore.entity.Member;
import com.dmstore.entity.MemberLevelConfig;
import com.dmstore.entity.TransactionRecord;
import com.dmstore.entity.SeatLockHistory;
import com.dmstore.entity.SysUser;
import com.dmstore.enums.MemberStatusEnum;
import com.dmstore.enums.TransactionTypeEnum;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.MemberLevelConfigMapper;
import com.dmstore.mapper.MemberMapper;
import com.dmstore.mapper.SeatLockHistoryMapper;
import com.dmstore.mapper.TransactionRecordMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.MemberService;
import com.dmstore.util.MoneyUtil;
import com.dmstore.util.SecurityUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberServiceImpl implements MemberService {

    private final MemberMapper memberMapper;
    private final MemberLevelConfigMapper memberLevelConfigMapper;
    private final TransactionRecordMapper transactionRecordMapper;
    private final SeatLockHistoryMapper seatLockHistoryMapper;
    private final SysUserMapper sysUserMapper;
    private final SecurityUtil securityUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public MemberResponse create(MemberCreateRequest request) {
        LambdaQueryWrapper<Member> phoneWrapper = new LambdaQueryWrapper<Member>()
                .eq(Member::getPhone, request.getPhone());
        if (memberMapper.selectCount(phoneWrapper) > 0) {
            throw new BusinessException(ErrorCode.MEMBER_PHONE_DUPLICATE);
        }
        Member member = new Member();
        member.setMemberId(snowflakeIdUtil.nextId());
        member.setStoreId(getCurrentStoreId());
        member.setName(request.getName());
        member.setPhone(request.getPhone());
        member.setLevel(1);
        member.setBalance(0);
        member.setTotalRecharge(0);
        member.setTotalSpent(0);
        member.setTotalGameCount(0);
        member.setSeatLockCount(0);
        member.setStatus(MemberStatusEnum.ACTIVE.getCode());
        member.setRemark(request.getRemark());
        member.setCreatedAt(LocalDateTime.now());
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.insert(member);
        return toMemberResponse(member);
    }

    @Override
    @Transactional
    public MemberResponse update(Long memberId, MemberCreateRequest request) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        if (!member.getPhone().equals(request.getPhone())) {
            LambdaQueryWrapper<Member> phoneWrapper = new LambdaQueryWrapper<Member>()
                    .eq(Member::getPhone, request.getPhone())
                    .ne(Member::getMemberId, memberId);
            if (memberMapper.selectCount(phoneWrapper) > 0) {
                throw new BusinessException(ErrorCode.MEMBER_PHONE_DUPLICATE);
            }
        }
        member.setName(request.getName());
        member.setPhone(request.getPhone());
        if (request.getRemark() != null) {
            member.setRemark(request.getRemark());
        }
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);
        return toMemberResponse(member);
    }

    @Override
    public MemberDetailResponse getDetail(Long memberId) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        MemberDetailResponse detail = new MemberDetailResponse();
        copyMemberFields(member, detail);
        List<MemberLevelConfig> configs = memberLevelConfigMapper.selectList(
                new LambdaQueryWrapper<MemberLevelConfig>().orderByAsc(MemberLevelConfig::getLevel));
        MemberLevelConfig currentConfig = configs.stream()
                .filter(c -> c.getLevel().equals(member.getLevel()))
                .findFirst().orElse(null);
        if (currentConfig != null) {
            detail.setLevelName(currentConfig.getLevelName());
            detail.setDiscountRate(currentConfig.getDiscountRate());
        }
        List<TransactionRecord> recentRecords = transactionRecordMapper.selectList(
                new LambdaQueryWrapper<TransactionRecord>()
                        .eq(TransactionRecord::getMemberId, memberId)
                        .orderByDesc(TransactionRecord::getCreatedAt)
                        .last("LIMIT 10"));
        List<TransactionResponse> recentTransactions = recentRecords.stream()
                .map(this::toTransactionResponse)
                .collect(Collectors.toList());
        detail.setRecentTransactions(recentTransactions);
        return detail;
    }

    @Override
    public PageResult<MemberResponse> queryPage(MemberQueryRequest request) {
        LambdaQueryWrapper<Member> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(w -> w.like(Member::getName, request.getKeyword())
                    .or().like(Member::getPhone, request.getKeyword()));
        }
        if (request.getLevel() != null) {
            wrapper.eq(Member::getLevel, request.getLevel());
        }
        if (request.getStatus() != null) {
            wrapper.eq(Member::getStatus, request.getStatus());
        }
        if (request.getStoreId() != null) {
            wrapper.eq(Member::getStoreId, request.getStoreId());
        }
        wrapper.orderByDesc(Member::getCreatedAt);
        Page<Member> page = new Page<>(request.getPage(), request.getSize());
        Page<Member> result = memberMapper.selectPage(page, wrapper);
        List<MemberResponse> records = result.getRecords().stream()
                .map(this::toMemberResponse)
                .collect(Collectors.toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    @Transactional
    public void recharge(MemberRechargeRequest request) {
        Member member = memberMapper.selectById(request.getMemberId());
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        if (Objects.equals(member.getStatus(), MemberStatusEnum.FROZEN.getCode())) {
            throw new BusinessException(ErrorCode.MEMBER_FROZEN);
        }
        int amountCents = MoneyUtil.yuanToCents(request.getAmount());
        int balanceBefore = member.getBalance();
        int balanceAfter = balanceBefore + amountCents;
        Long operatorId = securityUtil.getCurrentUserId();

        TransactionRecord record = new TransactionRecord();
        record.setRecordId(snowflakeIdUtil.nextId());
        record.setMemberId(member.getMemberId());
        record.setStoreId(member.getStoreId());
        record.setTransType(TransactionTypeEnum.RECHARGE.getCode());
        record.setAmount(amountCents);
        record.setBalanceBefore(balanceBefore);
        record.setBalanceAfter(balanceAfter);
        record.setPaymentMethod(request.getPaymentMethod());
        record.setRemark(request.getRemark());
        record.setOperatorId(operatorId);
        record.setCreatedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        transactionRecordMapper.insert(record);

        member.setBalance(balanceAfter);
        member.setTotalRecharge(member.getTotalRecharge() + amountCents);
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);

        autoUpdateLevel(member);
    }

    @Override
    @Transactional
    public void deduct(MemberDeductRequest request) {
        Member member = memberMapper.selectById(request.getMemberId());
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        if (Objects.equals(member.getStatus(), MemberStatusEnum.FROZEN.getCode())) {
            throw new BusinessException(ErrorCode.MEMBER_FROZEN);
        }
        int amountCents = MoneyUtil.yuanToCents(request.getAmount());
        int balanceBefore = member.getBalance() != null ? member.getBalance() : 0;
        if (balanceBefore < amountCents) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_BALANCE);
        }
        int balanceAfter = balanceBefore - amountCents;
        // 默认支付方式为余额(5)
        int paymentMethod = request.getPaymentMethod() != null ? request.getPaymentMethod() : 5;
        Long operatorId = securityUtil.getCurrentUserId();

        TransactionRecord record = new TransactionRecord();
        record.setRecordId(snowflakeIdUtil.nextId());
        record.setMemberId(member.getMemberId());
        record.setStoreId(member.getStoreId());
        record.setTransType(TransactionTypeEnum.CONSUME.getCode());
        record.setAmount(amountCents);
        record.setBalanceBefore(balanceBefore);
        record.setBalanceAfter(balanceAfter);
        record.setPaymentMethod(paymentMethod);
        record.setRemark(request.getRemark());
        record.setOperatorId(operatorId);
        record.setCreatedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        transactionRecordMapper.insert(record);

        member.setBalance(balanceAfter);
        member.setTotalSpent((member.getTotalSpent() != null ? member.getTotalSpent() : 0) + amountCents);
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);

        autoUpdateLevel(member);
    }

    @Override
    @Transactional
    public void freeze(Long memberId) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        member.setStatus(MemberStatusEnum.FROZEN.getCode());
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);
    }

    @Override
    @Transactional
    public void unfreeze(Long memberId) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        member.setStatus(MemberStatusEnum.ACTIVE.getCode());
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);
    }

    @Override
    public PageResult<TransactionResponse> queryTransactions(Long memberId, Integer page, Integer size, Integer transType, String startDate, String endDate) {
        LambdaQueryWrapper<TransactionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TransactionRecord::getMemberId, memberId);
        if (transType != null) {
            wrapper.eq(TransactionRecord::getTransType, transType);
        }
        if (StringUtils.hasText(startDate)) {
            LocalDateTime start = LocalDate.parse(startDate).atStartOfDay();
            wrapper.ge(TransactionRecord::getCreatedAt, start);
        }
        if (StringUtils.hasText(endDate)) {
            LocalDateTime end = LocalDate.parse(endDate).atTime(LocalTime.MAX);
            wrapper.le(TransactionRecord::getCreatedAt, end);
        }
        wrapper.orderByDesc(TransactionRecord::getCreatedAt);
        Page<TransactionRecord> p = new Page<>(page != null ? page : 1, size != null ? size : 20);
        Page<TransactionRecord> result = transactionRecordMapper.selectPage(p, wrapper);
        List<TransactionResponse> records = result.getRecords().stream()
                .map(this::toTransactionResponse)
                .collect(Collectors.toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public PageResult<TransactionResponse> queryAllTransactions(Integer page, Integer size, String keyword, Integer type, Integer paymentMethod, String startDate, String endDate) {
        // If keyword is provided, find matching member IDs first
        List<Long> memberIds = null;
        if (StringUtils.hasText(keyword)) {
            LambdaQueryWrapper<Member> memberWrapper = new LambdaQueryWrapper<>();
            memberWrapper.and(w -> w.like(Member::getName, keyword).or().like(Member::getPhone, keyword));
            memberIds = memberMapper.selectList(memberWrapper).stream()
                    .map(Member::getMemberId)
                    .collect(Collectors.toList());
            if (memberIds.isEmpty()) {
                return PageResult.of(0L, (long) (page != null ? page : 1), (long) (size != null ? size : 20), Collections.emptyList());
            }
        }

        LambdaQueryWrapper<TransactionRecord> wrapper = new LambdaQueryWrapper<>();
        if (memberIds != null && !memberIds.isEmpty()) {
            wrapper.in(TransactionRecord::getMemberId, memberIds);
        }
        if (type != null) {
            wrapper.eq(TransactionRecord::getTransType, type);
        }
        if (paymentMethod != null) {
            wrapper.eq(TransactionRecord::getPaymentMethod, paymentMethod);
        }
        if (StringUtils.hasText(startDate)) {
            LocalDateTime start = LocalDate.parse(startDate).atStartOfDay();
            wrapper.ge(TransactionRecord::getCreatedAt, start);
        }
        if (StringUtils.hasText(endDate)) {
            LocalDateTime end = LocalDate.parse(endDate).atTime(LocalTime.MAX);
            wrapper.le(TransactionRecord::getCreatedAt, end);
        }
        wrapper.orderByDesc(TransactionRecord::getCreatedAt);
        Page<TransactionRecord> p = new Page<>(page != null ? page : 1, size != null ? size : 20);
        Page<TransactionRecord> result = transactionRecordMapper.selectPage(p, wrapper);
        List<TransactionResponse> records = result.getRecords().stream()
                .map(this::toTransactionResponse)
                .collect(Collectors.toList());
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public BigDecimal getBalance(Long memberId) {
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return MoneyUtil.centsToYuan(member.getBalance());
    }

    @Override
    public List<MemberLevelConfig> getLevelConfigs() {
        return memberLevelConfigMapper.selectList(
                new LambdaQueryWrapper<MemberLevelConfig>().orderByAsc(MemberLevelConfig::getLevel));
    }

    @Override
    @Transactional
    public MemberLevelConfig updateLevelConfig(Long configId, MemberLevelConfig config) {
        MemberLevelConfig existing = memberLevelConfigMapper.selectById(configId);
        if (existing == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        existing.setLevelName(config.getLevelName());
        existing.setMinSpent(config.getMinSpent());
        existing.setDiscountRate(config.getDiscountRate());
        existing.setIconUrl(config.getIconUrl());
        existing.setDescription(config.getDescription());
        existing.setUpdatedAt(LocalDateTime.now());
        memberLevelConfigMapper.updateById(existing);
        return existing;
    }

    @Override
    @Transactional
    public Integer adjustSeatLock(Long memberId, int delta) {
        if (delta == 0) {
            throw new BusinessException(ErrorCode.MEMBER_SEAT_LOCK_INVALID);
        }
        Member member = memberMapper.selectById(memberId);
        if (member == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        int current = member.getSeatLockCount() != null ? member.getSeatLockCount() : 0;
        int after = current + delta;
        if (after < 0) {
            throw new BusinessException(ErrorCode.MEMBER_SEAT_LOCK_INVALID);
        }
        member.setSeatLockCount(after);
        member.setUpdatedAt(LocalDateTime.now());
        memberMapper.updateById(member);

        // 记录修改历史
        SeatLockHistory history = new SeatLockHistory();
        history.setHistoryId(snowflakeIdUtil.nextId());
        history.setMemberId(memberId);
        history.setStoreId(member.getStoreId());
        history.setOldCount(current);
        history.setNewCount(after);
        history.setDelta(delta);
        history.setOperatorId(securityUtil.getCurrentUserId());
        history.setCreatedAt(LocalDateTime.now());
        seatLockHistoryMapper.insert(history);

        return after;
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

    private void autoUpdateLevel(Member member) {
        List<MemberLevelConfig> configs = memberLevelConfigMapper.selectList(
                new LambdaQueryWrapper<MemberLevelConfig>().orderByDesc(MemberLevelConfig::getLevel));
        int newLevel = member.getLevel();
        for (MemberLevelConfig config : configs) {
            if (member.getTotalSpent() >= config.getMinSpent()) {
                newLevel = config.getLevel();
                break;
            }
        }
        if (newLevel != member.getLevel()) {
            member.setLevel(newLevel);
            member.setUpdatedAt(LocalDateTime.now());
            memberMapper.updateById(member);
            log.info("Member {} level auto-updated from {} to {}", member.getMemberId(), member.getLevel(), newLevel);
        }
    }

    private MemberResponse toMemberResponse(Member member) {
        MemberResponse resp = new MemberResponse();
        copyMemberFields(member, resp);
        return resp;
    }

    private void copyMemberFields(Member member, MemberResponse resp) {
        resp.setMemberId(member.getMemberId());
        resp.setName(member.getName());
        resp.setPhone(member.getPhone());
        resp.setLevel(member.getLevel());
        resp.setBalance(MoneyUtil.centsToYuan(member.getBalance()));
        resp.setTotalRecharge(MoneyUtil.centsToYuan(member.getTotalRecharge()));
        resp.setTotalSpent(MoneyUtil.centsToYuan(member.getTotalSpent()));
        resp.setTotalGameCount(member.getTotalGameCount());
        resp.setSeatLockCount(member.getSeatLockCount() != null ? member.getSeatLockCount() : 0);
        resp.setStatus(member.getStatus());
        resp.setRemark(member.getRemark());
        resp.setCreatedAt(member.getCreatedAt());
    }

    private TransactionResponse toTransactionResponse(TransactionRecord record) {
        TransactionResponse resp = new TransactionResponse();
        resp.setRecordId(record.getRecordId());
        resp.setMemberId(record.getMemberId());
        resp.setTransType(record.getTransType());
        resp.setAmount(MoneyUtil.centsToYuan(record.getAmount()));
        resp.setBalanceBefore(MoneyUtil.centsToYuan(record.getBalanceBefore()));
        resp.setBalanceAfter(MoneyUtil.centsToYuan(record.getBalanceAfter()));
        resp.setPaymentMethod(record.getPaymentMethod());
        resp.setBizType(record.getBizType());
        resp.setRemark(record.getRemark());
        resp.setCreatedAt(record.getCreatedAt());

        if (record.getMemberId() != null) {
            Member member = memberMapper.selectById(record.getMemberId());
            if (member != null) {
                resp.setMemberName(member.getName());
            }
        }
        if (record.getOperatorId() != null) {
            SysUser operator = sysUserMapper.selectById(record.getOperatorId());
            if (operator != null) {
                resp.setOperatorName(operator.getRealName());
            }
        }
        return resp;
    }
}
