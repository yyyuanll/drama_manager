package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dmstore.dto.response.PageResult;
import com.dmstore.dto.response.TransactionResponse;
import com.dmstore.entity.Member;
import com.dmstore.entity.SysUser;
import com.dmstore.entity.TransactionRecord;
import com.dmstore.mapper.MemberMapper;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.mapper.TransactionRecordMapper;
import com.dmstore.service.TransactionRecordService;
import com.dmstore.util.MoneyUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransactionRecordServiceImpl implements TransactionRecordService {

    private final TransactionRecordMapper transactionRecordMapper;
    private final MemberMapper memberMapper;
    private final SysUserMapper sysUserMapper;

    @Override
    public PageResult<TransactionResponse> queryPage(Integer page, Integer size, Long memberId, Integer transType, String startDate, String endDate) {
        LambdaQueryWrapper<TransactionRecord> wrapper = new LambdaQueryWrapper<>();
        if (memberId != null) {
            wrapper.eq(TransactionRecord::getMemberId, memberId);
        }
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
                .map(record -> {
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
                })
                .collect(Collectors.toList());

        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }
}
